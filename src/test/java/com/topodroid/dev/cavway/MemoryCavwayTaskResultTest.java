package com.topodroid.dev.cavway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;

import com.topodroid.TDX.R;
import com.topodroid.TDX.TDInstance;
import com.topodroid.dev.Device;
import com.topodroid.packetX.CavwayData;

import java.util.ArrayList;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowToast;

// A memory dump that stops before the last record (reply lost, link dropped) fills the dialog with
// what it read; the caver must be told that the dump is incomplete. A complete dump says nothing.
@RunWith(RobolectricTestRunner.class)
public class MemoryCavwayTaskResultTest
{
  private static class ListDialog extends CavwayMemoryDialog
  {
    int mUpdates = 0;
    ListDialog( Context ctx ) { super( ctx, null ); }
    @Override public void updateList( ArrayList< CavwayData > memory ) { ++ mUpdates; }
  }

  private Context mCtx;

  @Before public void setUp()
  {
    mCtx = RuntimeEnvironment.getApplication();
    TDInstance.context = mCtx;
  }

  private ListDialog finish( int requested, int read )
  {
    ListDialog dialog = new ListDialog( mCtx );
    MemoryCavwayTask task = new MemoryCavwayTask( null, dialog, Device.DISTO_CAVWAYX1, "00:11:22:33:44:77", requested, null );
    task.onPostExecute( read );
    return dialog;
  }

  @Test public void partialDumpIsReported()
  {
    ListDialog dialog = finish( 10, 4 );
    assertEquals( "dialog list not updated", 1, dialog.mUpdates );
    assertEquals( "partial dump not reported", mCtx.getString( R.string.read_failed ), ShadowToast.getTextOfLatestToast() );
  }

  @Test public void completeDumpIsSilent()
  {
    ListDialog dialog = finish( 10, 10 );
    assertEquals( "dialog list not updated", 1, dialog.mUpdates );
    assertNull( "toast after a complete dump", ShadowToast.getTextOfLatestToast() );
  }
}
