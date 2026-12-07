package com.topodroid.TDX;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.topodroid.prefs.TDSetting;
import com.topodroid.util.TDFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// With "Zipped symbols files" on (tester level), the survey ZIP export must carry points.zip with the enabled
// point symbols in it, so that an import on another phone can restore them. Invented survey (one leg) and an
// invented point symbol file in the private symbol folder.
@RunWith(RobolectricTestRunner.class)
public class ArchiverZipSymbolsTest
{
  private static final String SYMBOL = "esempio";

  private TopoDroidApp mApp;
  private DataHelper mData;
  private DataHelper mSavedData;
  private long mSavedSid;
  private String mSavedSurvey;
  private boolean mSavedTester;
  private boolean mSavedZipSymbols;
  private SymbolPointLibrary mSavedPointLib;
  private File mZip;

  @Before public void setUp() throws IOException
  {
    mApp = (TopoDroidApp) RuntimeEnvironment.getApplication();
    TDInstance.setContext( mApp ); // TDPath reads the private dir from it when the class loads
    mData = new DataHelper( mApp );
    assertTrue( "database not opened", mData.hasDB() );
    mSavedData       = TopoDroidApp.mData;
    mSavedSid        = TDInstance.sid;
    mSavedSurvey     = TDInstance.survey;
    mSavedTester     = TDLevel.overExpert;
    mSavedZipSymbols = TDSetting.mZipWithSymbols;
    mSavedPointLib   = BrushManager.mPointLib;
    TopoDroidApp.mData = mData;

    String survey = "Buca dell Esempio";
    long sid = mData.setSurvey( survey, SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "survey " + sid, sid > 0 );
    TDInstance.sid    = sid;
    TDInstance.survey = survey;
    TDPath.setSurveyPaths( survey );
    long id = mData.insertManualShot( sid, -1L, 0L, 0L, 5.0, 30.0, -5.0, 0.0, 1L, 0.0, 0L, 0L, 1L );
    assertTrue( "shot insert", id > 0 );
    mData.updateShotName( id, sid, "0", "1" );

    File manifest = new File( TDPath.getManifestFile() ); // the app makes this folder when it sets the work directory
    assertTrue( "manifest folder", manifest.getParentFile().isDirectory() || manifest.getParentFile().mkdirs() );
    mZip = new File( TDPath.getSurveyZipFile( survey ) );
    assertTrue( "zip folder", mZip.getParentFile().isDirectory() || mZip.getParentFile().mkdirs() );
    Files.deleteIfExists( mZip.toPath() );

    // one enabled point symbol, with its file in the private symbol folder
    File symbolFile = TDFile.getPrivateFile( TDPath.getSymbolPointDirname(), SYMBOL );
    assertTrue( "symbol folder", symbolFile.getParentFile().isDirectory() || symbolFile.getParentFile().mkdirs() );
    try ( FileOutputStream fos = new FileOutputStream( symbolFile ) ) {
      fos.write( ( "symbol point\n  th_name " + SYMBOL + "\nendsymbol\n" ).getBytes( StandardCharsets.UTF_8 ) );
    }
    SymbolPointLibrary lib = new SymbolPointLibrary();
    lib.mSymbols.add( new Symbol( 0, SYMBOL, null, null, 0 ) );
    BrushManager.mPointLib = lib;
    TDLevel.overExpert = true;
    TDSetting.mZipWithSymbols = true;
  }

  @After public void tearDown() throws IOException
  {
    if ( mZip != null ) Files.deleteIfExists( mZip.toPath() );
    TopoDroidApp.mData        = mSavedData;
    TDInstance.sid            = mSavedSid;
    TDInstance.survey         = mSavedSurvey;
    TDLevel.overExpert        = mSavedTester;
    TDSetting.mZipWithSymbols = mSavedZipSymbols;
    BrushManager.mPointLib    = mSavedPointLib;
    if ( mData != null ) mData.closeDatabase();
  }

  @Test public void exportCarriesThePointSymbols() throws IOException
  {
    assertTrue( "ZIP export failed", ( new Archiver() ).archiveSurvey( mApp, null ) );
    try ( ZipFile zf = new ZipFile( mZip ) ) {
      ZipEntry points = zf.getEntry( "points.zip" );
      assertNotNull( "points.zip not in the survey archive", points );
      boolean found = false;
      try ( InputStream is = zf.getInputStream( points ); ZipInputStream zin = new ZipInputStream( is ) ) {
        for ( ZipEntry ze = zin.getNextEntry(); ze != null; ze = zin.getNextEntry() ) {
          if ( SYMBOL.equals( ze.getName() ) ) found = true;
        }
      }
      assertTrue( "point symbol " + SYMBOL + " not in points.zip", found );
    }
  }
}
