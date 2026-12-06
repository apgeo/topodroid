package com.topodroid.TDX;

import com.topodroid.types.PlotType;
import com.topodroid.util.TDVersion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;

import org.junit.Test;

// The sketch loader (DrawingIO.doLoadDataInputStream) must report success only when it has read the
// items up to the end-of-items record: the drawing window relies on the result to decide whether the
// sketch can be saved over its .tdr file.
// Invented sketches with only media points, written with the app's own item writers. The loader must not
// add them to a drawing surface (not available on the JVM): either the sketch has no scrap record, or its
// items carry a scrap index that is not the one of the scrap, so that they are read and left out.
public class DrawingIOLoadResultTest
{
  private static DrawingPhotoPath photo( long id ) { return new DrawingPhotoPath( "", 10, 20, 0, "", id, 0 ); }
  private static DrawingAudioPath audio( long id ) { return new DrawingAudioPath( 30, 40, 0, "", id, 0 ); }

  private int mItemsEnd; // offset of the 'F' record in the last sketch written by fullSketch()

  private static void writeItems( DataOutputStream dos, int scrap ) throws IOException
  {
    audio( 8 ).toDataStream( dos, scrap );
    photo( 7 ).toDataStream( dos, scrap );
    audio( 10 ).toDataStream( dos, scrap );
  }

  private static void writeItems( DataOutputStream dos ) throws IOException { writeItems( dos, -1 ); }

  // the records that the sketch writer puts before the items: scrap (with empty palettes), bounding box, scrap index
  private static void writeHeader( DataOutputStream dos ) throws IOException
  {
    dos.write( 'S' );
    dos.writeUTF( "Pestera Inventata-1p" );
    dos.writeInt( (int)PlotType.PLOT_PLAN );
    dos.writeUTF( "" ); dos.writeUTF( "" ); dos.writeUTF( "" ); // point, line, area palettes
    dos.write( 'I' );
    dos.writeFloat( 0 ); dos.writeFloat( 0 ); dos.writeFloat( 100 ); dos.writeFloat( 100 );
    dos.writeInt( 0 ); // no north
    dos.write( 'N' );
    dos.writeInt( 0 );
  }

  // the plot-info record that the sketch writer puts after the items (DrawingIO.exportDataStream)
  private static void writePlotInfo( DataOutputStream dos ) throws IOException
  {
    dos.write( 'D' );
    for ( int k = 0; k < 5; ++k ) dos.writeFloat( 0 ); // xoffset, yoffset, azimuth, clino, intercept
    dos.writeUTF( "0" ); dos.writeUTF( "" ); dos.writeUTF( "" ); dos.writeUTF( "" ); // start, view, hide, nick
  }

  // a sketch as the app saves it: version, [scrap, bounding box, scrap index,] items, 'F', plot info, 'E'
  private byte[] fullSketch( int version, boolean header ) throws IOException
  {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    DataOutputStream dos = new DataOutputStream( bos );
    dos.write( 'V' );
    dos.writeInt( version );
    if ( header ) {
      writeHeader( dos );
      writeItems( dos, 1 ); // not the index of the scrap (0): the loader reads the items and leaves them out
    } else {
      writeItems( dos );
    }
    mItemsEnd = dos.size();
    dos.write( 'F' );
    writePlotInfo( dos );
    dos.write( 'E' );
    dos.flush();
    return bos.toByteArray();
  }

  private byte[] fullSketch( int version ) throws IOException { return fullSketch( version, false ); }

  private static boolean load( byte[] tdr, boolean complete )
  {
    DataInputStream dis = new DataInputStream( new ByteArrayInputStream( tdr ) );
    return DrawingIO.doLoadDataInputStream( null, dis, 0, 0, "Pestera Inventata", "Pestera Inventata-1p.tdr", null, null, complete, null );
  }

  @Test public void aFullSketchLoads() throws IOException
  {
    byte[] tdr = fullSketch( TDVersion.VERSION_TDR );
    assertTrue( "full sketch reported as failed", load( tdr, false ) );
    assertTrue( "full sketch reported as failed (complete load)", load( tdr, true ) );
  }

  // wherever the file is cut before the 'F' record (inside an item, between two items, after the last item)
  @Test public void aSketchCutBeforeTheEndOfTheItemsFailsToLoad() throws IOException
  {
    byte[] tdr = fullSketch( TDVersion.VERSION_TDR );
    int loaded = 0;
    for ( int len = 0; len < mItemsEnd; ++len ) {
      if ( load( Arrays.copyOf( tdr, len ), false ) ) ++ loaded;
    }
    assertEquals( "cuts before the end of the items (byte " + mItemsEnd + " of " + tdr.length + ") reported as loaded", 0, loaded );
  }

  // the same with the scrap, bounding-box and scrap-index records before the items: the cuts fall also inside them
  @Test public void aSketchWithHeaderRecordsCutBeforeTheEndOfTheItemsFailsToLoad() throws IOException
  {
    byte[] tdr = fullSketch( TDVersion.VERSION_TDR, true );
    assertTrue( "full sketch with header records reported as failed", load( tdr, false ) );
    int loaded = 0;
    for ( int len = 0; len < mItemsEnd; ++len ) {
      if ( load( Arrays.copyOf( tdr, len ), false ) ) ++ loaded;
    }
    assertEquals( "cuts before the end of the items (byte " + mItemsEnd + " of " + tdr.length + ") reported as loaded", 0, loaded );
  }

  // the items are all there: what is lost is the plot info and the station names, which the window does not read
  @Test public void aSketchCutAfterTheEndOfTheItemsLoads() throws IOException
  {
    byte[] tdr = fullSketch( TDVersion.VERSION_TDR );
    int failed = 0;
    for ( int len = mItemsEnd + 1; len <= tdr.length; ++len ) {
      if ( ! load( Arrays.copyOf( tdr, len ), false ) ) ++ failed;
    }
    assertEquals( "cuts after the end of the items (byte " + mItemsEnd + " of " + tdr.length + ") reported as failed", 0, failed );
  }

  @Test public void aSketchWithAnUnknownRecordFailsToLoad() throws IOException
  {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    DataOutputStream dos = new DataOutputStream( bos );
    dos.write( 'V' );
    dos.writeInt( TDVersion.VERSION_TDR );
    audio( 8 ).toDataStream( dos, -1 );
    dos.write( 'Q' ); // not a sketch record
    photo( 7 ).toDataStream( dos, -1 );
    dos.write( 'F' );
    dos.write( 'E' );
    dos.flush();
    assertFalse( "sketch read up to an unknown record reported as loaded", load( bos.toByteArray(), false ) );
  }

  @Test public void aSketchOfANewerVersionFailsToLoad() throws IOException
  {
    assertFalse( "sketch of a newer version reported as loaded", load( fullSketch( TDVersion.VERSION_TDR + 1 ), false ) );
  }

  // an area with two border points is read to its end and dropped by the loader: it is not a failure
  @Test public void aSketchWithADroppedItemLoads() throws IOException
  {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    DataOutputStream dos = new DataOutputStream( bos );
    dos.write( 'V' );
    dos.writeInt( TDVersion.VERSION_TDR );
    audio( 8 ).toDataStream( dos, -1 );
    dos.write( 'A' );
    dos.writeUTF( "water" ); dos.writeUTF( "" ); dos.writeUTF( "" ); // name, group, prefix
    dos.writeInt( 1 ); dos.write( 1 ); dos.writeFloat( 0 );           // count, visible, orientation
    dos.writeInt( 0 ); dos.writeInt( 0 ); dos.writeInt( 0 );          // level, scrap, scale
    dos.writeUTF( "" );                                               // options
    dos.writeInt( 2 );
    dos.writeFloat( 1 ); dos.writeFloat( 2 ); dos.write( 0 );
    dos.writeFloat( 3 ); dos.writeFloat( 4 ); dos.write( 0 );
    photo( 7 ).toDataStream( dos, -1 );
    dos.write( 'F' );
    dos.write( 'E' );
    dos.flush();
    assertTrue( "sketch with a two-point area reported as failed", load( bos.toByteArray(), false ) );
  }

  // deleting a photo that has no point in the sketch rewrites the .tdr without the 'F' record:
  // the plot info follows the last item. All the items are there.
  @Test public void aSketchWithThePlotInfoRightAfterTheItemsLoads() throws IOException
  {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    DataOutputStream dos = new DataOutputStream( bos );
    dos.write( 'V' );
    dos.writeInt( TDVersion.VERSION_TDR );
    writeItems( dos );
    writePlotInfo( dos );
    dos.write( 'E' );
    dos.flush();
    assertTrue( "sketch without the 'F' record reported as failed", load( bos.toByteArray(), false ) );
    assertTrue( "sketch without the 'F' record reported as failed (complete load)", load( bos.toByteArray(), true ) );
  }
}
