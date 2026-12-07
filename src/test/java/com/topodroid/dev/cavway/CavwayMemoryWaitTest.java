package com.topodroid.dev.cavway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.time.Duration;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowSystemClock;

// A Cavway memory dump asks for one record at a time and waits for its reply. If the reply never
// comes (link dropped, notification lost) the wait must end, or the dump task never finishes and
// every later AsyncTask on the serial executor (sketch saves, exports, calibration) queues behind it.
// No Bluetooth: the reading flag is set as readOneMemory sets it, and no reply is delivered.
@RunWith(RobolectricTestRunner.class)
public class CavwayMemoryWaitTest
{
  private CavwayComm mComm;

  @Before public void setUp()
  {
    mComm = new CavwayComm( RuntimeEnvironment.getApplication(), null, "00:11:22:33:44:77", null );
  }

  @After public void tearDown() { mComm.terminate(); }

  /** run syncWaitOnReadingMemory on a worker thread
   * @return the worker (its result in res[0]: null while running or for a void method)
   */
  private Thread startWait( final Object[] res ) throws Exception
  {
    mComm.syncSetReadingMemory( 1 ); // READ_MEMORY: a record has been asked for
    final Method wait = CavwayComm.class.getDeclaredMethod( "syncWaitOnReadingMemory" );
    wait.setAccessible( true );
    Thread t = new Thread() {
      @Override public void run() {
        try { res[0] = wait.invoke( mComm ); } catch ( Exception e ) { res[0] = e; }
      }
    };
    t.setDaemon( true ); // on the unfixed code it never ends
    t.start();
    return t;
  }

  @Test public void waitEndsWhenTheLinkIsDown() throws Exception
  {
    mComm.mBTConnected = false; // the link dropped during the dump
    Object[] res = new Object[1];
    Thread t = startWait( res );
    t.join( 3000 );
    assertFalse( "memory wait still running 3 s after the link dropped", t.isAlive() );
    assertEquals( "wait result", Boolean.FALSE, res[0] );
  }

  @Test public void replyInTimeEndsTheWait() throws Exception
  {
    mComm.mBTConnected = true;
    Object[] res = new Object[1];
    Thread t = startWait( res );
    Thread.sleep( 200 );
    mComm.syncClearReadingMemory(); // what handleOneMemory does when the reply arrives
    t.join( 1000 );
    assertFalse( "memory wait still running after the reply", t.isAlive() );
    assertTrue( "wait result " + res[0], res[0] == null || Boolean.TRUE.equals( res[0] ) ); // null: old void method
  }

  @Test public void waitEndsWhenTheReplyIsLost() throws Exception
  {
    mComm.mBTConnected = true; // link up, but the reply notification never arrives
    Object[] res = new Object[1];
    Thread t = startWait( res );
    Thread.sleep( 300 ); // let the worker take its deadline
    ShadowSystemClock.advanceBy( Duration.ofSeconds( 6 ) );
    t.join( 3000 );
    assertFalse( "memory wait still running 6 s (device clock) after the request", t.isAlive() );
    assertEquals( "wait result", Boolean.FALSE, res[0] );
  }
}
