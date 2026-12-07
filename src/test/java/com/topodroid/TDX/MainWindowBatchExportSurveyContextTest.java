package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Looper;

import com.topodroid.inport.ParserShot;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowToast;

// Batch export (main window, surveys dialog): every survey of the list must be written as it is
// written when it is exported alone from its own window - with its own station prefix and with its
// own data mode. The batch loop makes each survey the current survey in turn; an export that runs
// after the loop has moved on finds the next survey's prefix and the last survey's data mode.
// On a device the loop is usually ahead of the exports it queued. The test makes that order
// certain: the serial executor of the queued exports is kept busy (as by a sketch save still in
// progress) until the batch has reported its end.
// Invented surveys, invented shots.
@RunWith(RobolectricTestRunner.class)
public class MainWindowBatchExportSurveyContextTest
{
  private DataHelper mData;
  private MainWindow mMain;
  private CountDownLatch mRelease;

  @Before public void setUp() throws Exception
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx ); // TDPath reads the private dir from it when the class loads
    mData = new DataHelper( ctx );
    assertTrue( "database not opened", mData.hasDB() );
    TopoDroidApp.mData = mData;

    mMain = Robolectric.buildActivity( MainWindow.class ).get(); // attached, not created
    Field app = MainWindow.class.getDeclaredField( "mApp" );     // set by onCreate in the app
    app.setAccessible( true );
    app.set( mMain, (TopoDroidApp)ctx );

    mRelease = new CountDownLatch( 1 );
    AsyncTask.SERIAL_EXECUTOR.execute( new Runnable() {
      public void run() { try { mRelease.await( 60, TimeUnit.SECONDS ); } catch ( InterruptedException e ) { /* test over */ } }
    } );
  }

  @After public void tearDown()
  {
    mRelease.countDown();
    TopoDroidApp.mData = null;
    if ( mData != null ) mData.closeDatabase();
  }

  private void survey( String name, int datamode, float c1, float c2 )
  {
    long sid = mData.setSurvey( name, datamode );
    assertTrue( "setSurvey " + name + " returned " + sid, sid > 0 );
    ArrayList< ParserShot > shots = new ArrayList<>();
    shots.add( new ParserShot( "0", "1", 5.0f, 10.0f, c1, 0.0f, 1, 0, false, false, false, "" ) );
    shots.add( new ParserShot( "1", "2", 4.0f, 20.0f, c2, 0.0f, 1, 0, false, false, false, "" ) );
    mData.insertImportShots( sid, 1, shots );
  }

  // run the batch export, wait for its final toast, then let the queued exports (if any) run
  private void batchExport( String type, String filename, String prefix, String... surveys ) throws InterruptedException
  {
    mMain.doExport( type, filename, prefix, -1L, false, Arrays.asList( surveys ), false );
    for ( int k = 0; k < 400 && ShadowToast.getTextOfLatestToast() == null; ++k ) { // up to 20 s for the export thread
      shadowOf( Looper.getMainLooper() ).idle();
      Thread.sleep( 50 );
    }
    assertNotNull( "no toast at the end of the batch export", ShadowToast.getTextOfLatestToast() );
    mRelease.countDown();
    final CountDownLatch done = new CountDownLatch( 1 ); // runs after everything the batch has queued
    AsyncTask.SERIAL_EXECUTOR.execute( new Runnable() { public void run() { done.countDown(); } } );
    assertTrue( "queued exports did not end", done.await( 20, TimeUnit.SECONDS ) );
    shadowOf( Looper.getMainLooper() ).idle();
  }

  private static String exported( String survey, String ext ) throws IOException
  {
    File file = new File( TDPath.getSurveyDir( survey ) + "/out/" + survey + ext );
    assertTrue( "no export file " + file, file.exists() );
    return new String( Files.readAllBytes( file.toPath() ), StandardCharsets.ISO_8859_1 );
  }

  @Test public void eachSurveyIsExportedWithItsOwnPrefix() throws Exception
  {
    survey( "pestera_inventata", SurveyInfo.DATAMODE_NORMAL, 30.0f, -15.0f );
    survey( "buca_esempio",      SurveyInfo.DATAMODE_NORMAL,  2.0f,   3.0f );
    batchExport( "Compass", "with_prefix.dat", "with_prefix", "pestera_inventata", "buca_esempio" );

    String first = exported( "pestera_inventata", ".dat" );
    assertTrue( "first survey without its own station prefix:\n" + first, first.contains( "pestera_inventata-0 pestera_inventata-1 " ) );
    String second = exported( "buca_esempio", ".dat" );
    assertTrue( "second survey without its own station prefix:\n" + second, second.contains( "buca_esempio-0 buca_esempio-1 " ) );
  }

  @Test public void normalSurveyKeepsItsClinoWhenADivingSurveyFollows() throws Exception
  {
    survey( "pestera_inventata_2", SurveyInfo.DATAMODE_NORMAL, 30.0f, -15.0f );
    survey( "sifone_inventato",    SurveyInfo.DATAMODE_DIVING,  2.0f,   3.5f ); // depths
    batchExport( "Compass", "x.dat", null, "pestera_inventata_2", "sifone_inventato" );

    String normal = exported( "pestera_inventata_2", ".dat" );
    // 5 m = 16.40 ft, azimuth 10, clino 30
    assertTrue( "leg 0-1 of the normal survey lost its clino:\n" + normal, normal.contains( "0 1 16.40 10.0 30.0 " ) );
    assertTrue( "leg 1-2 of the normal survey lost its clino:\n" + normal, normal.contains( "1 2 13.12 20.0 -15.0 " ) );
  }

  @Test public void toastCountsTheSurveysWritten() throws Exception
  {
    survey( "pestera_inventata_3", SurveyInfo.DATAMODE_NORMAL, 30.0f, -15.0f );
    survey( "buca_esempio_3",      SurveyInfo.DATAMODE_NORMAL,  2.0f,   3.0f );
    batchExport( "Compass", "x.dat", null, "pestera_inventata_3", "buca_esempio_3" );
    assertEquals( "Compass export: 2 surveys", ShadowToast.getTextOfLatestToast() );
    assertTrue( exported( "pestera_inventata_3", ".dat" ).contains( "SURVEY NAME: pestera_inventata_3" ) );
    assertTrue( exported( "buca_esempio_3", ".dat" ).contains( "SURVEY NAME: buca_esempio_3" ) );
  }
}
