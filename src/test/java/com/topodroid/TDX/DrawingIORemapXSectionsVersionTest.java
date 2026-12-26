package com.topodroid.TDX;

import com.topodroid.util.TDVersion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

// The station remap (DrawingIO.doRemapStationXSections) reads each item of a plan/profile sketch with the
// version of the file and writes it back with the current writers. The header must then say the current
// version: a sketch last saved before the line and area layouts changed (604088, 604096, 604098) must
// still be read to its end after the remap. A sketch of a newer version is left as it is.
//
// The fixtures are invented sketches written by DrawingIODropMediaOldVersionTest, read back with the
// app's sketch loader. The remap stops at the end of the items ('F'), so the station names are not listed.
public class DrawingIORemapXSectionsVersionTest
{
  private final DrawingIODropMediaOldVersionTest fixtures = new DrawingIODropMediaOldVersionTest();

  @Before public void setUp() throws Exception { fixtures.tmp.create(); }
  @After  public void tearDown() { fixtures.tmp.delete(); }

  // the items of the sketch of version v, without the station names after 'F'
  private static String items( int v ) { return DrawingIODropMediaOldVersionTest.sketch( v, true, 'E' ); }

  private void remap( int v ) throws Exception
  {
    File tdr = fixtures.writeSketch( v, -1, 'F' );
    assertEquals( "fixture, version " + v, DrawingIODropMediaOldVersionTest.sketch( v, true, 'F' ),
                  DrawingIODropMediaOldVersionTest.load( tdr ) );
    assertTrue( "remap result", remap( tdr ) );
    assertEquals( "items of the remapped sketch, version " + v, items( v ),
                  DrawingIODropMediaOldVersionTest.load( tdr ) );
    assertEquals( "version in the header of the remapped file", TDVersion.VERSION_TDR,
                  DrawingIODropMediaOldVersionTest.version( tdr ) );
  }

  // 6.4.87 and before: lines without scale, areas without scale and options
  @Test public void aSketchSavedBeforeTheLineScaleKeepsItsItems() throws Exception { remap( 604087 ); }

  // 6.4.88 - 6.4.95: lines with scale, areas without scale and options
  @Test public void aSketchSavedBeforeTheAreaScaleKeepsItsItems() throws Exception { remap( 604095 ); }

  // 6.4.96 - 6.4.97: areas with scale, without options
  @Test public void aSketchSavedBeforeTheAreaOptionsKeepsItsItems() throws Exception { remap( 604097 ); }

  // control: the current format
  @Test public void aSketchInTheCurrentFormatKeepsItsItems() throws Exception { remap( TDVersion.VERSION_TDR ); }

  // a sketch of a newer version: the remap must not guess its format, the file is not touched
  @Test public void aSketchOfANewerVersionIsLeftAsItIs() throws Exception
  {
    File tdr = fixtures.writeSketch( TDVersion.VERSION_TDR + 1, -1, 'F' );
    byte[] before = Files.readAllBytes( tdr.toPath() );
    assertFalse( "remap of a newer sketch reported success",
                 remap( tdr ) );
    assertTrue( "file of a newer version changed", Arrays.equals( before, Files.readAllBytes( tdr.toPath() ) ) );
  }

  /** remap as SurveyWindow does: write the .tmp file, then move it over the sketch if the remap succeeded */
  private static boolean remap( File tdr ) throws java.io.IOException
  {
    String tmp = tdr.getPath() + ".tmp";
    if ( ! DrawingIO.doRemapStationXSections( tdr.getPath(), tmp, new ArrayList< StationMap >(), "inv-xs-" ) ) return false;
    com.topodroid.util.TDFile.moveFile( tmp, tdr.getPath() );
    return true;
  }
}
