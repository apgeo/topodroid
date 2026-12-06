package com.topodroid.TDX;

import com.topodroid.types.PlotType;
import com.topodroid.util.TDVersion;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

// Deleting a photo from the photo list rewrites the sketch .tdr without that photo point
// (DrawingIO.changeTdrFileDropMedia). The item format of the .tdr changed several times: lines got
// "l-side" (602055) and "scale" (604088), areas "scale" (604096) and "options" (604098), photo points
// the geocode and the picture (602067). A sketch last saved by an older TopoDroid must come out of the
// rewrite as a file the sketch loader reads to the end, with every item except the dropped photo, and
// with the values the items had (l-side, level, scale, outline, control points, area count, picture).
//
// The fixture is an invented sketch, written here field by field in the format of the given version,
// and read back with the app's sketch loader (DrawingIO.doLoadDataInputStream).
// There is no symbol library in a JVM test: an item's symbol name comes back in its "-symbol" option.
public class DrawingIODropMediaOldVersionTest
{
  @Rule public TemporaryFolder tmp = new TemporaryFolder();

  // ---------------------------------------------------------------- fixture: one item per record type

  // a point is x, y, or x, y, x1, y1, x2, y2 with its two control points
  private static float[] p( float... c ) { return c; }

  private static void writePoints( DataOutputStream dos, float[][] pts ) throws IOException
  {
    dos.writeInt( pts.length );
    for ( float[] pt : pts ) {
      dos.writeFloat( pt[0] ); dos.writeFloat( pt[1] );
      dos.write( ( pt.length == 6 )? 1 : 0 );
      if ( pt.length == 6 ) for ( int k = 2; k < 6; ++k ) dos.writeFloat( pt[k] );
    }
  }

  private static void writeLine( DataOutputStream dos, int v, String name, boolean closed, float[]... pts ) throws IOException
  {
    dos.write( 'L' );
    dos.writeUTF( name ); dos.writeUTF( "" );          // th-name, group
    dos.write( closed ? 1 : 0 ); dos.write( 0 ); dos.writeInt( 1 ); // closed, reversed, outline
    if ( v >= 602055 ) dos.writeInt( 3 );              // l-side
    dos.writeInt( 2 ); dos.writeInt( 0 );              // level, scrap
    if ( v >= 604088 ) dos.writeInt( 1 );              // scale
    dos.writeUTF( "" );                                // options
    writePoints( dos, pts );
  }

  private static void writeArea( DataOutputStream dos, int v, String name, float[]... pts ) throws IOException
  {
    dos.write( 'A' );
    dos.writeUTF( name ); dos.writeUTF( "" ); dos.writeUTF( "a" ); // th-name, group, prefix
    dos.writeInt( 4 ); dos.write( 1 ); dos.writeFloat( 0 );        // count, visible, orientation
    dos.writeInt( 2 ); dos.writeInt( 0 );                          // level, scrap
    if ( v >= 604096 ) dos.writeInt( 1 );                          // scale
    if ( v >= 604098 ) dos.writeUTF( "" );                         // options
    writePoints( dos, pts );
  }

  private static void writePoint( DataOutputStream dos, String name ) throws IOException
  {
    dos.write( 'P' );
    dos.writeFloat( 50 ); dos.writeFloat( 60 );
    dos.writeUTF( name ); dos.writeUTF( "" );            // th-name, group
    dos.writeFloat( 0 ); dos.writeInt( 0 );              // orientation, scale
    dos.writeInt( 2 ); dos.writeInt( 0 );                // level, scrap
    dos.writeUTF( "" ); dos.writeUTF( "" );              // text, options
  }

  private static void writeLabel( DataOutputStream dos, String text ) throws IOException
  {
    dos.write( 'T' );
    dos.writeFloat( 70 ); dos.writeFloat( 80 );
    dos.writeFloat( 0 ); dos.writeInt( 0 );              // orientation, scale
    dos.writeInt( 2 ); dos.writeInt( 0 );                // level, scrap
    dos.writeUTF( text ); dos.writeUTF( "" );            // text, options
  }

  private static void writePhoto( DataOutputStream dos, int v, int id, boolean picture ) throws IOException
  {
    dos.write( 'Y' );
    dos.writeFloat( 10 ); dos.writeFloat( 20 );
    dos.writeFloat( 0 ); dos.writeInt( 0 );              // orientation, scale
    dos.writeInt( 2 ); dos.writeInt( 0 );                // level, scrap
    dos.writeUTF( "" ); dos.writeUTF( "" );              // text, options
    dos.writeInt( id );
    if ( v >= 602067 ) {
      dos.writeUTF( "inv" );                             // geocode
      dos.writeInt( picture ? 1 : 0 );
      if ( picture ) { dos.writeFloat( 12 ); dos.writeFloat( 22 ); dos.writeFloat( 1.5f ); } // x, y, size
    }
  }

  private static void writeAudio( DataOutputStream dos, int id ) throws IOException
  {
    dos.write( 'Z' );
    dos.writeFloat( 30 ); dos.writeFloat( 40 );
    dos.writeFloat( 0 ); dos.writeInt( 0 );              // orientation, scale
    dos.writeInt( 2 ); dos.writeInt( 0 );                // level, scrap
    dos.writeUTF( "" ); dos.writeUTF( "" );              // text, options
    dos.writeInt( id );
  }

  private static void writeSpecial( DataOutputStream dos ) throws IOException
  {
    dos.write( 'J' );
    dos.writeInt( 0 ); dos.writeFloat( 5 ); dos.writeFloat( 6 ); // type, x, y
    dos.writeInt( 2 ); dos.writeInt( 0 );                        // level, scrap
  }

  private static void writeUserStation( DataOutputStream dos, String name ) throws IOException
  {
    dos.write( 'U' );
    dos.writeFloat( 90 ); dos.writeFloat( 95 ); dos.writeInt( 0 ); // x, y, scale
    dos.writeInt( 2 ); dos.writeInt( 0 );                          // level, scrap
    dos.writeUTF( name );
  }

  private static void writeStationName( DataOutputStream dos, String name ) throws IOException
  {
    dos.write( 'X' );
    dos.writeFloat( 15 ); dos.writeFloat( 25 ); dos.writeUTF( name );
    dos.writeInt( 2 ); dos.writeInt( 0 );                          // level, scrap
    dos.writeInt( (int)PlotType.PLOT_NULL );                       // no x-section
  }

  private static void writePlotInfo( DataOutputStream dos, boolean tag ) throws IOException
  {
    if ( tag ) dos.write( 'D' );
    dos.writeFloat( 1 ); dos.writeFloat( 2 ); dos.writeFloat( 30 ); dos.writeFloat( 0 ); dos.writeFloat( 0 ); // offsets, azimuth, clino, intercept
    dos.writeUTF( "0" ); dos.writeUTF( "" ); dos.writeUTF( "" ); dos.writeUTF( "" );                          // start, view, hide, nick
  }

  private int mTail; // where the items of the last written sketch end
  private int mBad;  // where its bad record is

  // an invented plan in the item format of tdr version v: photo 7 has drawing before and after it
  private File writeSketch( int v ) throws IOException { return writeSketch( v, -1, 'F' ); }

  static final int NO_END = -1; // nothing follows the items
  static final int NO_TAG = -2; // the plot info without its 'D', and the station names

  // bad_record: a record code no reader knows, put among the items (-1: none)
  // end: what follows the items:
  //      'F'     the station names and 'E' (a sketch as it is saved, before the plot info was added)
  //      'D'     the plot info, the station names and 'E': a sketch that lost its 'F' in a photo delete
  //      NO_TAG  the same without the 'D' byte: a sketch that lost 'F' and 'D' in two photo deletes
  //      NO_END  nothing: a file that ends after its last item
  //      other   that byte only, as the last byte of the file
  private File writeSketch( int v, int bad_record, int end ) throws IOException
  {
    File file = new File( tmp.getRoot(), "Pestera Inventata-1p.tdr" );
    try ( DataOutputStream dos = new DataOutputStream( new FileOutputStream( file ) ) ) {
      dos.write( 'V' ); dos.writeInt( v );
      dos.write( 'S' ); dos.writeUTF( "Pestera Inventata-1p" ); dos.writeInt( (int)PlotType.PLOT_PLAN );
      dos.writeUTF( "" ); dos.writeUTF( "" ); dos.writeUTF( "" );   // palettes: points, lines, areas
      dos.write( 'I' );
      dos.writeFloat( 0 ); dos.writeFloat( 0 ); dos.writeFloat( 100 ); dos.writeFloat( 100 ); dos.writeInt( 0 );
      dos.write( 'N' ); dos.writeInt( 0 );
      writeLine( dos, v, "wall", false, p( 1, 2 ), p( 3, 4 ), p( 5, 6 ) );
      writeAudio( dos, 8 );
      writeArea( dos, v, "water", p( 1, 1 ), p( 9, 1 ), p( 9, 9 ) );
      writePhoto( dos, v, 7, false );
      writeLabel( dos, "sala inventata" );
      writeLine( dos, v, "pit", false, p( 7, 8 ), p( 9, 10 ) );
      writeLine( dos, v, "border", true, p( 20, 20 ), p( 30, 20, 22, 18, 28, 18 ), p( 25, 30 ) ); // closed, with a Bezier point
      mBad = dos.size();
      if ( bad_record >= 0 ) dos.write( bad_record );
      writePhoto( dos, v, 9, true );
      writePoint( dos, "stalagmite" );
      writeSpecial( dos );
      writeUserStation( dos, "1" );
      mTail = dos.size();
      if ( end == 'F' || end == 'D' || end == NO_TAG ) {
        if ( end == 'F' ) dos.write( 'F' ); else writePlotInfo( dos, end == 'D' );
        writeStationName( dos, "0" );
        writeStationName( dos, "1" );
        dos.write( 'E' );
      } else if ( end != NO_END ) {
        dos.write( end );
      }
    }
    return file;
  }

  // what the loader must list for the sketch of version v; a field that version v did not have has its default
  private static String line( int v, String points )
  {
    return "line " + points + " l-side " + ( v >= 602055 ? 3 : -1 ) + " level 2 scale " + ( v >= 604088 ? 1 : 0 ) + " outline 1";
  }

  private static String area( int v, String points )
  {
    return "area " + points + " count 4 level 2 scale " + ( v >= 604096 ? 1 : 0 );
  }

  private static String photo( int v, int id ) { return "photo " + id + " code " + ( v >= 602067 ? "inv" : "-" ); }

  private static String sketch( int v, boolean with_photo_7 ) { return sketch( v, with_photo_7, 'F' ); }

  // the loader reads the station names only after 'F'
  private static String sketch( int v, boolean with_photo_7, int end )
  {
    return "[" + line( v, "wall 3pt to 5.0 6.0" ) + ", audio 8, " + area( v, "water 3pt to 9.0 9.0" ) + ", "
         + ( with_photo_7 ? photo( v, 7 ) + ", " : "" )
         + "label sala inventata, " + line( v, "pit 2pt to 9.0 10.0" ) + ", "
         + line( v, "border 3pt closed cp 22.0 18.0 28.0 18.0 to 25.0 30.0" ) + ", " + photo( v, 9 ) + ", "
         + ( v >= 602067 ? "picture 9 at 12.0 22.0 size 1.5, " : "" )
         + "point stalagmite, special, user station 1"
         + ( end == 'F' ? ", station 0, station 1" : "" ) + "]";
  }

  // ---------------------------------------------------------------- reading back with the sketch loader

  // the word after the first "-symbol": the symbol name of the item in the file
  private static String symbol( String options )
  {
    int pos = ( options == null )? -1 : options.indexOf( "-symbol " );
    if ( pos < 0 ) return "(no symbol option)";
    return options.substring( pos + 8 ).split( " " )[0];
  }

  private static String describe( DrawingPath p )
  {
    if ( p instanceof DrawingLinePath ) {
      DrawingLinePath l = (DrawingLinePath)p;
      StringBuilder sb = new StringBuilder( "line " + symbol( l.mOptions ) + " " + l.size() + "pt" );
      if ( l.isClosed() ) sb.append( " closed" );
      for ( LinePoint pt = l.mFirst; pt != null; pt = pt.mNext ) {
        if ( pt.has_cp ) sb.append( " cp " + pt.x1 + " " + pt.y1 + " " + pt.x2 + " " + pt.y2 );
      }
      sb.append( " to " + l.mLast.x + " " + l.mLast.y );
      sb.append( " l-side " + l.getLSide() + " level " + l.mLevel + " scale " + l.mScale + " outline " + l.mOutline );
      return sb.toString();
    }
    if ( p instanceof DrawingAreaPath ) {
      DrawingAreaPath a = (DrawingAreaPath)p;
      return "area " + symbol( a.mOptions ) + " " + a.size() + "pt to " + a.mLast.x + " " + a.mLast.y
           + " count " + a.mAreaCnt + " level " + a.mLevel + " scale " + a.mScale;
    }
    if ( p instanceof DrawingPhotoPath ) {
      String code = ((DrawingPhotoPath)p).getCode();
      return "photo " + ((DrawingPhotoPath)p).mId + " code " + ( ( code == null || code.length() == 0 )? "-" : code );
    }
    if ( p instanceof DrawingPicturePath ) {
      DrawingPicturePath pic = (DrawingPicturePath)p;
      return "picture " + pic.mId + " at " + pic.cx + " " + pic.cy + " size " + pic.mPhotoSize;
    }
    if ( p instanceof DrawingAudioPath )   return "audio " + ((DrawingAudioPath)p).mId;
    if ( p instanceof DrawingLabelPath )   return "label " + ((DrawingLabelPath)p).mPointText;
    if ( p instanceof DrawingStationName ) return "station " + ((DrawingStationName)p).getName();
    if ( p instanceof DrawingPointPath )   return "point " + symbol( p.mOptions );
    if ( p instanceof DrawingSpecialPath ) return "special";
    return p.getClass().getSimpleName();
  }

  // The loader hands every item it reads to the drawing surface. This one only lists them.
  // It is created without running the constructor of the view (see newSurface).
  static class ListingSurface extends DrawingSurface
  {
    List< String > mItems;
    ListingSurface() { super( null, null ); }
    @Override public void addDrawingPath( DrawingPath path ) { mItems.add( describe( path ) ); }
    @Override public void addDrawingStationUser( DrawingStationUser path ) { mItems.add( "user station " + path.name() ); }
  }

  private static ListingSurface newSurface() throws Exception
  {
    Class< ? > unsafe = Class.forName( "sun.misc.Unsafe" );
    Field the_unsafe = unsafe.getDeclaredField( "theUnsafe" );
    the_unsafe.setAccessible( true );
    ListingSurface surface = (ListingSurface)unsafe.getMethod( "allocateInstance", Class.class )
                                                   .invoke( the_unsafe.get( null ), ListingSurface.class );
    surface.mItems = new ArrayList<>();
    return surface;
  }

  // the items the sketch loader gets from the file, stations after 'F' included
  // (what the loader returns is not looked at: some of the files here have no end of the items)
  private static String load( File file ) throws Exception
  {
    ListingSurface surface = newSurface();
    DataInputStream dis = new DataInputStream( new FileInputStream( file ) );
    DrawingIO.doLoadDataInputStream( surface, dis, 0, 0, "Pestera Inventata", file.getPath(),
                                     new SymbolsPalette(), null, true, null );
    return surface.mItems.toString();
  }

  private static int version( File file ) throws IOException
  {
    try ( DataInputStream dis = new DataInputStream( new FileInputStream( file ) ) ) {
      assertEquals( 'V', dis.read() );
      return dis.readInt();
    }
  }

  // ---------------------------------------------------------------- tests

  // The rewritten file must end with the bytes of the original from offset "from" on, and these must come
  // right after the item that came before them: its last three bytes are compared too, so a byte that is
  // added there (the end marker written twice, a 0xFF at the end of the file) is seen like one that is dropped.
  // The item before "from" is the user station (00 01 '1': its name) or a line (its last point): the end of
  // its record does not depend on the symbol library.
  private static void assertCopiedFrom( String what, int from, byte[] before, byte[] after )
  {
    int len = before.length - from + 3;
    assertTrue( what + ": the rewritten file is too short", after.length >= len );
    assertArrayEquals( what, Arrays.copyOfRange( before, from - 3, before.length ),
                       Arrays.copyOfRange( after, after.length - len, after.length ) );
  }

  // what follows the items must be in the rewritten file as it was, the end marker included, and nothing else
  private void assertTailCopied( byte[] before, byte[] after )
  {
    assertArrayEquals( "fixture: end of the last item", new byte[] { 0, 1, '1' }, Arrays.copyOfRange( before, mTail - 3, mTail ) );
    assertCopiedFrom( "end of the last item and records after the items", mTail, before, after );
  }

  private void dropPhoto7( int v ) throws Exception { dropPhoto7( v, 'F' ); }

  private void dropPhoto7( int v, int end ) throws Exception
  {
    File tdr = writeSketch( v, -1, end );
    byte[] before = Files.readAllBytes( tdr.toPath() );
    assertEquals( "fixture, version " + v, sketch( v, true, end ), load( tdr ) );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertEquals( "after the photo delete, version " + v, sketch( v, false, end ), load( tdr ) );
    assertEquals( "version of the rewritten file", TDVersion.VERSION_TDR, version( tdr ) );
    assertTailCopied( before, Files.readAllBytes( tdr.toPath() ) );
    assertFalse( "temporary file left behind", new File( tdr.getPath() + "_x" ).exists() );
  }

  // control: the same sketch in the current format
  @Test public void aSketchInTheCurrentFormatKeepsItsItems() throws Exception { dropPhoto7( TDVersion.VERSION_TDR ); }

  // 6.4.87 and before: lines without scale, areas without scale and options
  @Test public void aSketchSavedBeforeTheLineScaleKeepsItsItems() throws Exception { dropPhoto7( 604087 ); }

  // 6.4.88 - 6.4.95: lines with scale, areas without scale and options
  @Test public void aSketchSavedBeforeTheAreaScaleKeepsItsItems() throws Exception { dropPhoto7( 604095 ); }

  // 6.4.96 - 6.4.97: areas with scale, without options
  @Test public void aSketchSavedBeforeTheAreaOptionsKeepsItsItems() throws Exception { dropPhoto7( 604097 ); }

  // before 6.2.66: photo points without geocode and picture
  // (not 602066: that version wrote a photo size after the id, which no reader reads)
  @Test public void aSketchSavedBeforeThePhotoGeocodeKeepsItsItems() throws Exception { dropPhoto7( 602065 ); }

  // before 6.2.55: lines without l-side
  @Test public void aSketchSavedBeforeTheLineSideKeepsItsItems() throws Exception { dropPhoto7( 602054 ); }

  // the oldest version that is rewritten: from 401161 on every item has its scrap index
  @Test public void aSketchOfTheOldestConvertedVersionKeepsItsItems() throws Exception { dropPhoto7( 401161 ); }

  // a sketch that lost its 'F' in an earlier photo delete: the plot info 'D' follows the last item
  @Test public void anOlderSketchEndedByThePlotInfoKeepsItsItems() throws Exception { dropPhoto7( 604087, 'D' ); }

  // A sketch in the current format, and the photo is not in it: all the items are read and written back,
  // and whatever follows the last item must be in the file as it was, from its first byte on.
  // (the items are not compared byte by byte: without a symbol library their symbol names are written as "user")
  private void deleteAPhotoThatIsNotThere( int end, int times ) throws Exception
  {
    File tdr = writeSketch( TDVersion.VERSION_TDR, -1, end );
    byte[] before = Files.readAllBytes( tdr.toPath() );
    for ( int k = 1; k <= times; ++k ) {
      assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 6 ) );
      assertTailCopied( before, Files.readAllBytes( tdr.toPath() ) );
      assertEquals( "items after delete " + k, sketch( TDVersion.VERSION_TDR, true, end ), load( tdr ) );
    }
  }

  // the plot info 'D' follows the last item (the sketch lost its 'F' in an earlier photo delete)
  @Test public void aCurrentSketchEndedByThePlotInfoKeepsIt() throws Exception { deleteAPhotoThatIsNotThere( 'D', 1 ); }

  // two such deletes with no save of the sketch in between
  @Test public void twoPhotoDeletesInARowKeepWhatFollowsTheItems() throws Exception { deleteAPhotoThatIsNotThere( 'D', 2 ); }

  // the sketch has already lost 'F' and 'D': the numbers of the plot info follow the last item
  @Test public void aCurrentSketchThatLostThePlotInfoTagKeepsTheRest() throws Exception { deleteAPhotoThatIsNotThere( NO_TAG, 1 ); }

  // a byte that is no record code is the last byte of the file
  @Test public void aCurrentSketchWithAnUnknownLastByteKeepsIt() throws Exception { deleteAPhotoThatIsNotThere( 'Q', 1 ); }

  // A byte that is no record code among the items: every reader stops there. It is kept where it is, with
  // all that follows it, so the loader gets the same items before and after the delete.
  @Test public void aCurrentSketchWithAnUnknownByteAmongTheItemsKeepsIt() throws Exception
  {
    File tdr = writeSketch( TDVersion.VERSION_TDR, 'Q', 'F' );
    byte[] before = Files.readAllBytes( tdr.toPath() );
    String items = load( tdr );
    assertEquals( "fixture", sketch( TDVersion.VERSION_TDR, true ).split( ", photo 9" )[0] + "]", items );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 6 ) );
    assertEquals( 'Q', before[ mBad ] );
    assertCopiedFrom( "end of the item before the unknown byte, and the file from that byte on", mBad, before,
                      Files.readAllBytes( tdr.toPath() ) );
    assertEquals( "items after the delete", items, load( tdr ) );
  }

  // the file ends after its last item (as after a station remap and a photo delete): there is nothing to keep,
  // and nothing may be added
  @Test public void aCurrentSketchWithoutTheEndOfItemsKeepsItsItems() throws Exception { deleteAPhotoThatIsNotThere( NO_END, 1 ); }

  // the photo is not in the sketch: nothing is dropped and the sketch is still read to the end
  @Test public void anOlderSketchWithoutThatPhotoKeepsItsItems() throws Exception
  {
    File tdr = writeSketch( 604087 );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 6 ) );
    assertEquals( sketch( 604087, true ), load( tdr ) );
  }

  // an audio point is dropped the same way
  @Test public void droppingAnAudioPointOfAnOlderSketchKeepsTheOtherItems() throws Exception
  {
    File tdr = writeSketch( 604087 );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_AUDIO, 8 ) );
    assertEquals( sketch( 604087, true ).replace( ", audio 8", "" ), load( tdr ) );
  }

  private void assertLeftAsItIs( File tdr ) throws IOException
  {
    byte[] before = Files.readAllBytes( tdr.toPath() );
    assertFalse( "rewritten", DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertTrue( "file changed", Arrays.equals( before, Files.readAllBytes( tdr.toPath() ) ) );
    assertFalse( "temporary file left behind", new File( tdr.getPath() + "_x" ).exists() );
  }

  // a record the rewrite does not know, in an older sketch: it cannot be brought to the current format
  @Test public void anOlderSketchThatCannotBeReadToTheEndIsLeftAsItIs() throws Exception
  {
    assertLeftAsItIs( writeSketch( 604087, 'Q', 'F' ) );
  }

  // an older sketch cut after its last item: neither 'F' nor 'E' (nor 'D') is reached
  @Test public void anOlderSketchWithoutTheEndOfItemsIsLeftAsItIs() throws Exception
  {
    assertLeftAsItIs( writeSketch( 604087, -1, NO_END ) );
  }

  // the sketch loader refuses a file written by a newer TopoDroid: the rewrite must not guess its format
  @Test public void aSketchOfANewerVersionIsLeftAsItIs() throws Exception
  {
    assertLeftAsItIs( writeSketch( TDVersion.VERSION_TDR + 1 ) );
  }

  // before 401160 the station records after 'F' had another format, and they are copied as they are
  @Test public void aSketchOlderThanTheStationFormatIsLeftAsItIs() throws Exception
  {
    assertLeftAsItIs( writeSketch( 401159 ) );
  }

  // the stations after 'F' are not touched by the rewrite
  @Test public void theRecordsAfterTheItemsAreCopiedAsTheyAre() throws Exception
  {
    File tdr = writeSketch( 604087 );
    byte[] before = Files.readAllBytes( tdr.toPath() );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertTailCopied( before, Files.readAllBytes( tdr.toPath() ) );
  }
}
