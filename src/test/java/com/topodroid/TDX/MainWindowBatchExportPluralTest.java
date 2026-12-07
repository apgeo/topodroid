package com.topodroid.TDX;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

// Batch export ends with a toast built from the plural export_data_batch, inside a plain Thread.
// A translation can carry that plural with no items (Czech does): getQuantityString then throws
// and, with nobody to catch it in that thread, the process dies. The export must end with a
// toast in such a language, not with an uncaught exception.
@RunWith(RobolectricTestRunner.class)
@Config(qualifiers = "cs")
public class MainWindowBatchExportPluralTest
{
  private Thread.UncaughtExceptionHandler mOldHandler;
  private final List< Throwable > mUncaught = Collections.synchronizedList( new ArrayList< Throwable >() );

  @Before public void setUp()
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx );
    mOldHandler = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler( new Thread.UncaughtExceptionHandler() {
      public void uncaughtException( Thread t, Throwable e ) { mUncaught.add( e ); }
    } );
  }

  @After public void tearDown() { Thread.setDefaultUncaughtExceptionHandler( mOldHandler ); }

  @Test public void batchExportEndsWithAToastInCzech() throws InterruptedException
  {
    MainWindow main = new MainWindow();
    // no surveys: the loop exports nothing and the thread goes straight to the final toast
    main.doExport( "Therion", "pestera_inventata.th", null, -1L, false, new ArrayList< String >(), false );
    for ( int k = 0; k < 200; ++k ) { // up to 10 s for the export thread
      shadowOf( Looper.getMainLooper() ).idle();
      if ( ShadowToast.getTextOfLatestToast() != null || ! mUncaught.isEmpty() ) break;
      Thread.sleep( 50 );
    }
    assertTrue( "export thread died: " + mUncaught, mUncaught.isEmpty() );
    assertNotNull( "no toast at the end of the batch export", ShadowToast.getTextOfLatestToast() );
  }
}
