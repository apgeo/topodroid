package com.topodroid.TDX;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.database.sqlite.SQLiteException;

import com.topodroid.prefs.TDSetting;
import com.topodroid.types.PlotType;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// ZIP export of the current survey to the default zip file (zip/<survey>.zip, "overwrite" on, as by default):
// the export must say that it failed when an entry or the archive itself could not be written, and the
// archive of an earlier export must still be there, unchanged, after a failed one.
// Invented survey (three legs, one sketch, one photo of random bytes) in the Robolectric files directory.
@RunWith(RobolectricTestRunner.class)
public class ArchiverExportAtomicTest
{
  private static final byte[] PREVIOUS = "previous archive of Pestera Inventata".getBytes( StandardCharsets.UTF_8 );
  private static int mCount = 0; // the database is the same for all the tests of the class: one survey each

  /** the survey database, with a plot query that can be made to fail as on a database error */
  static class Data extends DataHelper
  {
    boolean mFailPlots = false;
    Data( Context ctx ) { super( ctx ); }
    @Override List< PlotInfo > selectAllPlots( long sid, long status )
    {
      if ( mFailPlots ) throw new SQLiteException( "disk I/O error" );
      return super.selectAllPlots( sid, status );
    }
  }

  private String mSurvey;

  private TopoDroidApp mApp;
  private Data mData;
  private DataHelper mSavedData;
  private long mSavedSid;
  private String mSavedSurvey;
  private File mZip;
  private File mTmp;
  private File mSketch;
  private boolean mSavedOverExpert;
  private boolean mSavedZipWithSymbols;
  private SymbolPointLibrary mSavedPointLib;

  @Before public void setUp() throws IOException
  {
    mApp = (TopoDroidApp) RuntimeEnvironment.getApplication();
    TDInstance.setContext( mApp ); // TDPath reads the private dir from it when the class loads
    mData = new Data( mApp );
    assertTrue( "database not opened", mData.hasDB() );
    mSavedData   = TopoDroidApp.mData;
    mSavedSid    = TDInstance.sid;
    mSavedSurvey = TDInstance.survey;
    mSavedOverExpert     = TDLevel.overExpert;
    mSavedZipWithSymbols = TDSetting.mZipWithSymbols;
    mSavedPointLib       = BrushManager.mPointLib;
    TopoDroidApp.mData = mData;

    mSurvey = "Pestera Inventata " + ( ++ mCount );
    long sid = mData.setSurvey( mSurvey, SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "survey " + sid, sid > 0 );
    TDInstance.sid    = sid;
    TDInstance.survey = mSurvey;
    TDPath.setSurveyPaths( mSurvey );
    leg( sid, "0", "1" );
    leg( sid, "1", "2" );
    leg( sid, "2", "3" );
    long pid = mData.insertPlot( sid, -1L, "1p", PlotType.PLOT_PLAN, 0L, "0", "", 0, 0, 1, 0, 0, "", "", 0 );
    assertTrue( "plot insert", pid >= 0 );
    mSketch = new File( TDPath.getSurveyPlotTdrFile( mSurvey, "1p" ) );
    write( mSketch, "invented sketch".getBytes( StandardCharsets.UTF_8 ) );

    File manifest = new File( TDPath.getManifestFile() ); // the app makes this folder when it sets the work directory
    assertTrue( "manifest folder", manifest.getParentFile().isDirectory() || manifest.getParentFile().mkdirs() );

    mZip = new File( TDPath.getSurveyZipFile( mSurvey ) );
    mTmp = new File( mZip.getPath() + ".tmp" );
    assertTrue( "zip folder", mZip.getParentFile().isDirectory() || mZip.getParentFile().mkdirs() );
    Files.deleteIfExists( mZip.toPath() );
    Files.deleteIfExists( mTmp.toPath() );
    assertTrue( "ZIP overwrite is the default", TDSetting.mZipOverwrite );
  }

  @After public void tearDown() throws IOException
  {
    if ( mSketch != null ) mSketch.setReadable( true, false );
    if ( mZip != null ) Files.deleteIfExists( mZip.toPath() );
    if ( mTmp != null ) Files.deleteIfExists( mTmp.toPath() );
    TopoDroidApp.mData = mSavedData;
    TDInstance.sid     = mSavedSid;
    TDInstance.survey  = mSavedSurvey;
    TDLevel.overExpert        = mSavedOverExpert;
    TDSetting.mZipWithSymbols = mSavedZipWithSymbols;
    BrushManager.mPointLib    = mSavedPointLib;
    if ( mData != null ) mData.closeDatabase();
  }

  private static void write( File file, byte[] bytes ) throws IOException
  {
    try ( FileOutputStream fos = new FileOutputStream( file ) ) { fos.write( bytes ); }
  }

  private void leg( long sid, String from, String to )
  {
    long id = mData.insertManualShot( sid, -1L, 0L, 0L, 5.0, 30.0, -5.0, 0.0, 1L, 0.0, 0L, 0L, 1L );
    assertTrue( "shot insert " + from + "-" + to, id > 0 );
    mData.updateShotName( id, sid, from, to );
  }

  /** the sketch file is there but it cannot be read: the archive cannot be complete */
  private void makeSketchUnreadable()
  {
    assertTrue( mSketch.setReadable( false, false ) );
    assumeTrue( "file permissions are not enforced for this user", ! mSketch.canRead() );
  }

  private boolean export() { return ( new Archiver() ).archiveSurvey( mApp, null ); }

  @Test public void exportWritesACompleteArchiveOverThePreviousOne() throws IOException
  {
    write( mZip, PREVIOUS );
    assertTrue( "ZIP export of a healthy survey failed", export() );
    TreeSet< String > names = new TreeSet<>();
    try ( ZipFile zf = new ZipFile( mZip ) ) {
      for ( Enumeration< ? extends ZipEntry > e = zf.entries(); e.hasMoreElements(); ) names.add( e.nextElement().getName() );
    }
    assertEquals( "archive entries", "[" + mSurvey + "-1p.tdr, manifest, survey.sql]", names.toString() );
    assertFalse( "temporary file left in the zip folder", mTmp.exists() );
  }

  // Tester level with "Zipped symbols files": the symbol zips are handled as before (their entries do not
  // count for the result), so the export of a healthy survey still succeeds.
  @Test public void exportWithZippedSymbolsStillSucceeds() throws IOException
  {
    TDLevel.overExpert        = true;
    TDSetting.mZipWithSymbols = true;
    BrushManager.mPointLib    = new SymbolPointLibrary(); // a loaded library: points.zip is written and offered to the archive
    File points = com.topodroid.util.TDFile.getExternalFile( null, "points.zip" );
    try {
      assertTrue( "ZIP export of a healthy survey failed with zipped symbols on", export() );
      assertTrue( "the symbol block was not reached: no points.zip", points.isFile() );
      assertTrue( "no archive", mZip.isFile() );
      assertFalse( "temporary file left in the zip folder", mTmp.exists() );
    } finally {
      Files.deleteIfExists( points.toPath() );
    }
  }

  @Test public void exportFailsWhenASketchFileCannotBeAdded()
  {
    makeSketchUnreadable();
    assertFalse( "ZIP export reported success, but the sketch file of plot 1p is not in the archive", export() );
  }

  @Test public void failedExportKeepsThePreviousArchive() throws IOException
  {
    write( mZip, PREVIOUS );
    makeSketchUnreadable();
    export();
    assertTrue( "the previous archive is gone", mZip.isFile() );
    assertArrayEquals( "the previous archive was overwritten by an incomplete one", PREVIOUS, Files.readAllBytes( mZip.toPath() ) );
    assertFalse( "temporary file left in the zip folder", mTmp.exists() );
  }

  // the plots are read after the manifest and the data have been written to the archive
  @Test public void exportThatDiesHalfwayKeepsThePreviousArchive() throws IOException
  {
    write( mZip, PREVIOUS );
    mData.mFailPlots = true;
    try {
      export();
      fail( "the database error did not reach the caller" );
    } catch ( SQLiteException expected ) { }
    assertArrayEquals( "the previous archive was overwritten by an incomplete one", PREVIOUS, Files.readAllBytes( mZip.toPath() ) );
    assertFalse( "temporary file left in the zip folder", mTmp.exists() );
  }

  // /dev/full accepts the open and fails every write with "No space left on device", like a full storage.
  // Whichever of the two names the export opens, it writes to the full device.
  @Test public void exportFailsWhenTheStorageIsFull() throws IOException
  {
    File full = new File( "/dev/full" );
    assumeTrue( "no /dev/full on this machine", full.exists() );
    Files.createSymbolicLink( mZip.toPath(), full.toPath() );
    Files.createSymbolicLink( mTmp.toPath(), full.toPath() );
    byte[] photo = new byte[ 65536 ]; // does not compress: the write fails while the photo is added
    ( new Random( 20261207L ) ).nextBytes( photo );
    write( new File( TDPath.getSurveyPhotoDir( mSurvey ), "1.jpg" ), photo );
    assertFalse( "ZIP export reported success, but nothing could be written: no space left on the device", export() );
  }
}
