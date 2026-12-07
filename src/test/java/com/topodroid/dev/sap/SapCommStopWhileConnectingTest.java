package com.topodroid.dev.sap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.topodroid.TDX.ListerHandler;
import com.topodroid.dev.DataType;
import com.topodroid.dev.ble.BleCallback;
import com.topodroid.dev.ble.BleComm;
import com.topodroid.dev.ble.BleOperation;
import com.topodroid.dev.ble.BleOpsQueue;

import java.lang.reflect.Field;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

// The SAP connects with an auto-connect GATT, which stays pending until the instrument shows up.
// Stopping the download before the link is up must cancel that pending connection: otherwise the
// GATT connects whenever the SAP is next switched on and its shots go into the open survey.
// No Bluetooth here: a recording callback stands in for the GATT, an idle op for the connect op.
@RunWith(RobolectricTestRunner.class)
public class SapCommStopWhileConnectingTest
{
  private static class RecordingCallback extends BleCallback
  {
    int mCloses = 0;
    RecordingCallback( BleComm comm ) { super( comm, true ); }
    @Override public void disconnectCloseGatt() { ++ mCloses; }
  }

  private static Object get( Object obj, Class<?> cls, String name ) throws Exception
  {
    Field f = cls.getDeclaredField( name );
    f.setAccessible( true );
    return f.get( obj );
  }

  private static void set( Object obj, Class<?> cls, String name, Object value ) throws Exception
  {
    Field f = cls.getDeclaredField( name );
    f.setAccessible( true );
    f.set( obj, value );
  }

  @Test public void stopWhileConnectingCancelsThePendingConnection() throws Exception
  {
    final SapComm comm = new SapComm( null, "00:11:22:33:44:66", null, 6 ); // no remote device: nothing is really connected
    comm.downloadData( "00:11:22:33:44:66", new ListerHandler(), DataType.DATA_SHOT, 0 ); // sets the lister
    assertTrue( "lister not set by downloadData", get( comm, SapComm.class, "mLister" ) != null );

    // the state connectSapDevice leaves while the instrument is off: an auto-connect callback
    // and a connect op that has been executed but has not completed
    RecordingCallback callback = new RecordingCallback( comm );
    set( comm, BleComm.class, "mCallback", callback );
    BleOpsQueue queue = (BleOpsQueue)get( comm, BleComm.class, "mQps" );
    queue.enqueueOp( new BleOperation( null, comm ) {
      @Override public void execute() { } // like BleOpConnect, completes only on a GATT callback
    } );
    assertFalse( "connect op not pending", queue.isIdle() );
    assertFalse( "comm says connected", comm.isConnected() );

    comm.disconnectDevice(); // the user stops the download

    assertEquals( "pending auto-connect GATT not closed", 1, callback.mCloses );
    assertTrue( "connect op still pending in the ops queue", queue.isIdle() );
    assertNull( "lister kept after stop", get( comm, SapComm.class, "mLister" ) );
  }
}
