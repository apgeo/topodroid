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
// rewrite as a file the sketch loader reads to the end, with every item except the dropped photo.
//
// The fixture is an invented sketch, written here field by field in the format of the given version,
// and read back with the app's sketch loader (DrawingIO.doLoadDataInputStream).
// There is no symbol library in a JVM test: an item's symbol name comes back in its "-symbol" option.
public class DrawingIODropMediaOldVersionTest
{
  @Rule public TemporaryFolder tmp = new TemporaryFolder();

  // ---------------------------------------------------------------- fixture: one item per record type

  private static void writePoints( DataOutputStream dos, float[] xy ) throws IOException
  {
    dos.writeInt( xy.length / 2 );
    for ( int k = 0; k < xy.length; k += 2 ) {
      dos.writeFloat( xy[k] ); dos.writeFloat( xy[k+1] ); dos.write( 0 ); // no control points
    }
  }

  private static void writeLine( DataOutputStream dos, int v, String name, float... xy ) throws IOException
  {
    dos.write( 'L' );
    dos.writeUTF( name ); dos.writeUTF( "" );          // th-name, group
    dos.write( 0 ); dos.write( 0 ); dos.writeInt( 1 ); // closed, reversed, outline
    if ( v >= 602055 ) dos.writeInt( 3 );              // l-side
    dos.writeInt( 2 ); dos.writeInt( 0 );              // level, scrap
    if ( v >= 604088 ) dos.writeInt( 1 );              // scale
    dos.writeUTF( "" );                                // options
    writePoints( dos, xy );
  }

  private static void writeArea( DataOutputStream dos, int v, String name, float... xy ) throws IOException
  {
    dos.write( 'A' );
    dos.writeUTF( name ); dos.writeUTF( "" ); dos.writeUTF( "a" ); // th-name, group, prefix
    dos.writeInt( 4 ); dos.write( 1 ); dos.writeFloat( 0 );        // count, visible, orientation
    dos.writeInt( 2 ); dos.writeInt( 0 );                          // level, scrap
    if ( v >= 604096 ) dos.writeInt( 1 );                          // scale
    if ( v >= 604098 ) dos.writeUTF( "" );                         // options
    writePoints( dos, xy );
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

  // an invented plan in the item format of tdr version v: photo 7 has drawing before and after it
  private File writeSketch( int v ) throws IOException { return writeSketch( v, -1 ); }

  private File writeSketch( int v, int bad_record ) throws IOException
  {
    File file = new File( tmp.getRoot(), "Pestera Inventata-1p.tdr" );
    try ( DataOutputStream dos = new DataOutputStream( new FileOutputStream( file ) ) ) {
      dos.write( 'V' ); dos.writeInt( v );
      dos.write( 'S' ); dos.writeUTF( "Pestera Inventata-1p" ); dos.writeInt( (int)PlotType.PLOT_PLAN );
      dos.writeUTF( "" ); dos.writeUTF( "" ); dos.writeUTF( "" );   // palettes: points, lines, areas
      dos.write( 'I' );
      dos.writeFloat( 0 ); dos.writeFloat( 0 ); dos.writeFloat( 100 ); dos.writeFloat( 100 ); dos.writeInt( 0 );
      dos.write( 'N' ); dos.writeInt( 0 );
      writeLine( dos, v, "wall", 1, 2, 3, 4, 5, 6 );
      writeAudio( dos, 8 );
      writeArea( dos, v, "water", 1, 1, 9, 1, 9, 9 );
      writePhoto( dos, v, 7, false );
      writeLabel( dos, "sala inventata" );
      writeLine( dos, v, "pit", 7, 8, 9, 10 );
      if ( bad_record >= 0 ) dos.write( bad_record );
      writePhoto( dos, v, 9, true );
      writePoint( dos, "stalagmite" );
      writeSpecial( dos );
      writeUserStation( dos, "1" );
      dos.write( 'F' );
      writeStationName( dos, "0" );
      writeStationName( dos, "1" );
      dos.write( 'E' );
    }
    return file;
  }

  private static String sketch( int v, boolean with_photo_7 )
  {
    return "[line wall 3pt to 5.0 6.0, audio 8, area water 3pt to 9.0 9.0, "
         + ( with_photo_7 ? "photo 7, " : "" )
         + "label sala inventata, line pit 2pt to 9.0 10.0, photo 9, "
         + ( v >= 602067 ? "picture 9, " : "" )
         + "point stalagmite, special, user station 1, station 0, station 1]";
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
      return "line " + symbol( l.mOptions ) + " " + l.size() + "pt to " + l.mLast.x + " " + l.mLast.y;
    }
    if ( p instanceof DrawingAreaPath ) {
      DrawingAreaPath a = (DrawingAreaPath)p;
      return "area " + symbol( a.mOptions ) + " " + a.size() + "pt to " + a.mLast.x + " " + a.mLast.y;
    }
    if ( p instanceof DrawingPhotoPath )   return "photo " + ((DrawingPhotoPath)p).mId;
    if ( p instanceof DrawingPicturePath ) return "picture " + ((DrawingPicturePath)p).mId;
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
  private static String load( File file ) throws Exception
  {
    ListingSurface surface = newSurface();
    DataInputStream dis = new DataInputStream( new FileInputStream( file ) );
    assertTrue( DrawingIO.doLoadDataInputStream( surface, dis, 0, 0, "Pestera Inventata", file.getPath(),
                                                 new SymbolsPalette(), null, true, null ) );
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

  private void dropPhoto7( int v ) throws Exception
  {
    File tdr = writeSketch( v );
    assertEquals( "fixture, version " + v, sketch( v, true ), load( tdr ) );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertEquals( "after the photo delete, version " + v, sketch( v, false ), load( tdr ) );
    assertEquals( "version of the rewritten file", TDVersion.VERSION_TDR, version( tdr ) );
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

  // before 6.2.67: photo points without geocode and picture
  @Test public void aSketchSavedBeforeThePhotoGeocodeKeepsItsItems() throws Exception { dropPhoto7( 602066 ); }

  // before 6.2.55: lines without l-side
  @Test public void aSketchSavedBeforeTheLineSideKeepsItsItems() throws Exception { dropPhoto7( 602054 ); }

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
    assertEquals( sketch( 604087, true ).replace( "audio 8, ", "" ), load( tdr ) );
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
    assertLeftAsItIs( writeSketch( 604087, 'Q' ) );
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
    byte[] after = Files.readAllBytes( tdr.toPath() );
    int tail = 0;
    while ( before[ before.length - 1 - tail ] != 'F' ) ++tail; // the fixture has no other 'F' byte after the items
    assertArrayEquals( Arrays.copyOfRange( before, before.length - 1 - tail, before.length ),
                       Arrays.copyOfRange( after,  after.length  - 1 - tail, after.length ) );
  }
}
