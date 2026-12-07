package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import com.topodroid.num.NumStation;
import com.topodroid.num.TDNum;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.BlockType;
import com.topodroid.types.ExtendType;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// Loop closure must apply the magnetic declination once, as the data reduction without loop closure does.
// Invented survey: lead-in leg 0-1, then a loop of three or four legs, declination 3 degrees.
// Robolectric only because the loop closure reads the app context (analytics, debug-build check).
@RunWith(RobolectricTestRunner.class)
public class TDNumLoopClosureDeclinationTest
{
  private static final float DECL = 3.0f;

  @Before
  public void setContext() { TDInstance.setContext( RuntimeEnvironment.getApplication() ); }

  @After
  public void restoreLoopClosure() { TDSetting.mLoopClosure = TDSetting.LOOP_NONE; }

  private static DBlock leg( String from, String to, float d, float b, float c )
  {
    return new DBlock( from, to, d, b, c, 0, ExtendType.EXTEND_RIGHT, BlockType.MAIN_LEG, 0 );
  }

  private static TDNum reduce( List< DBlock > data, int loop_closure )
  {
    TDSetting.mLoopClosure = loop_closure;
    return new TDNum( data, "0", DECL, null );
  }

  private static void assertSameStations( TDNum expected, TDNum actual, String[] names, double tol )
  {
    for ( String name : names ) {
      NumStation se = expected.getStation( name );
      NumStation sa = actual.getStation( name );
      assertNotNull( "station " + name, se );
      assertNotNull( "station " + name, sa );
      assertEquals( "station " + name + " east", se.e, sa.e, tol );
      assertEquals( "station " + name + " south", se.s, sa.s, tol );
      assertEquals( "station " + name + " vertical", se.v, sa.v, tol );
    }
  }

  // a loop that closes exactly needs no correction: the stations must stay where they are without loop closure
  @Test
  public void closedTriangleKeepsStations()
  {
    List< DBlock > data = new ArrayList<>();
    data.add( leg( "0", "1", 5.0f,  45.0f, -10.0f ) );
    data.add( leg( "1", "2", 10.0f,   0.0f, 0.0f ) );
    data.add( leg( "2", "3", 10.0f, 120.0f, 0.0f ) );
    data.add( leg( "3", "1", 10.0f, 240.0f, 0.0f ) );
    TDNum none   = reduce( data, TDSetting.LOOP_NONE );
    TDNum cycles = reduce( data, TDSetting.LOOP_CYCLES );
    // leg 1-2 points to true north + declination: 10 m at azimuth 3 degrees
    NumStation s1 = cycles.getStation( "1" );
    NumStation s2 = cycles.getStation( "2" );
    assertEquals( "leg 1-2 east offset (10 m at azimuth 0 + 3 decl)",
      10.0 * Math.sin( Math.toRadians( DECL ) ), s2.e - s1.e, 1.0e-3 );
    assertSameStations( none, cycles, new String[] { "0", "1", "2", "3" }, 1.0e-3 );
  }

  // a square with 0.1 m misclosure: each station moves by less than the misclosure, not by a rotation of the loop
  @Test
  public void misclosedSquareStaysNearUncorrected()
  {
    List< DBlock > data = new ArrayList<>();
    data.add( leg( "0", "1", 5.0f,  45.0f, -10.0f ) );
    data.add( leg( "1", "2", 10.0f,   0.0f, 0.0f ) );
    data.add( leg( "2", "3", 10.0f,  90.0f, 0.0f ) );
    data.add( leg( "3", "4", 10.0f, 180.0f, 0.0f ) );
    data.add( leg( "4", "1", 10.1f, 270.0f, 0.0f ) );
    TDNum none     = reduce( data, TDSetting.LOOP_NONE );
    TDNum cycles   = reduce( data, TDSetting.LOOP_CYCLES );
    TDNum weighted = reduce( data, TDSetting.LOOP_WEIGHTED );
    assertSameStations( none, cycles,   new String[] { "0", "1", "2", "3", "4" }, 0.1 );
    assertSameStations( none, weighted, new String[] { "0", "1", "2", "3", "4" }, 0.1 );
  }
}
