package com.topodroid.num;

import static org.junit.Assert.assertTrue;

import com.topodroid.TDX.DBlock;
import com.topodroid.TDX.TDInstance;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.BlockType;
import com.topodroid.types.ExtendType;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// Weighted loop closure must close every loop: after the correction each leg must join its two
// stations exactly (as with loop closure "cycles"). Invented networks of two to four loops; station positions are drawn at random
// (fixed seeds), the legs get a few centimetres of measurement error and a declination of 3 degrees.
// Branch lengths decide the column order of the loop-branch matrix, so each network is tried with
// many random layouts.
// Robolectric only because the loop closure reads the app context (analytics, debug-build check).
@RunWith(RobolectricTestRunner.class)
public class TDNumWeightedLoopClosureTest
{
  private static final float DECL = 3.0f;
  private static final double TOL = 0.005; // m: the corrected legs must close every loop within this
  private static final int LAYOUTS = 40;

  // networks as node-to-node edges; each edge is surveyed as two legs through a middle station
  private static final String[][] THETA = { // 2 loops
    { "A", "B" }, { "A", "B" }, { "A", "B" } };
  private static final String[][] CHAIN = { // 3 loops in a row, and a dead-end passage at D
    { "A", "B" }, { "A", "B" }, { "B", "C" }, { "B", "C" }, { "C", "D" }, { "C", "D" }, { "D", "E" } };
  private static final String[][] PRISM = { // 4 loops
    { "A", "B" }, { "B", "C" }, { "C", "A" }, { "D", "E" }, { "E", "F" }, { "F", "D" },
    { "A", "D" }, { "B", "E" }, { "C", "F" } };
  private static final String[][] THETAS = { // two thetas joined by a passage: 4 loops
    { "A", "B" }, { "A", "B" }, { "A", "B" }, { "B", "X" }, { "X", "Y" }, { "X", "Y" }, { "X", "Y" } };

  @Before
  public void setContext() { TDInstance.context = RuntimeEnvironment.getApplication(); }

  @After
  public void restoreLoopClosure() { TDSetting.mLoopClosure = TDSetting.LOOP_NONE; }

  private static DBlock leg( String from, String to, double east, double north, double up ) throws Exception
  {
    double h = Math.sqrt( east*east + north*north );
    float d = (float)Math.sqrt( h*h + up*up );
    float b = (float)( Math.toDegrees( Math.atan2( east, north ) ) - DECL ); // the instrument reads magnetic azimuths
    if ( b < 0 ) b += 360;
    float c = (float)Math.toDegrees( Math.atan2( up, h ) );
    Constructor< DBlock > cstr = DBlock.class.getDeclaredConstructor(
      String.class, String.class, float.class, float.class, float.class, float.class, int.class, int.class, int.class );
    cstr.setAccessible( true );
    return cstr.newInstance( from, to, d, b, c, 0.0f, ExtendType.EXTEND_RIGHT, BlockType.MAIN_LEG, 0 );
  }

  private static List< DBlock > survey( String[][] edges, Random rnd ) throws Exception
  {
    java.util.Map< String, double[] > pos = new java.util.HashMap<>();
    pos.put( "0", new double[] { 0, 0, 0 } );
    for ( String[] edge : edges ) {
      for ( String n : edge ) {
        if ( ! pos.containsKey( n ) ) pos.put( n, new double[] { 60*rnd.nextDouble(), 60*rnd.nextDouble(), 10*rnd.nextDouble() } );
      }
    }
    List< DBlock > data = new ArrayList<>();
    double[] a = pos.get( edges[0][0] );
    data.add( leg( "0", edges[0][0], a[0], a[1], a[2] ) ); // entrance leg
    int k = 0;
    for ( String[] edge : edges ) {
      double[] p1 = pos.get( edge[0] );
      double[] p2 = pos.get( edge[1] );
      double[] m = new double[3];
      for ( int j = 0; j < 3; ++j ) m[j] = ( p1[j] + p2[j] )/2 + 8 * ( rnd.nextDouble() - 0.5 );
      String mid = "m" + (++k);
      data.add( leg( edge[0], mid, m[0] - p1[0] + err( rnd ), m[1] - p1[1] + err( rnd ), m[2] - p1[2] + err( rnd ) ) );
      data.add( leg( mid, edge[1], p2[0] - m[0] + err( rnd ), p2[1] - m[1] + err( rnd ), p2[2] - m[2] + err( rnd ) ) );
    }
    return data;
  }

  private static double err( Random rnd ) { return 0.05 * ( 2 * rnd.nextDouble() - 1 ); }

  // @return the largest distance between a leg end and its station after the reduction
  private static double maxLegGap( TDNum num )
  {
    double gap = 0;
    for ( NumShot sh : num.getShots() ) {
      double d = sh.length();
      double b = Math.toRadians( sh.bearing() );
      double c = Math.toRadians( sh.clino() );
      double h = d * Math.cos( c );
      double de = sh.to.e - sh.from.e - h * Math.sin( b );
      double ds = sh.to.s - sh.from.s + h * Math.cos( b );
      double dv = sh.to.v - sh.from.v + d * Math.sin( c );
      gap = Math.max( gap, Math.sqrt( de*de + ds*ds + dv*dv ) );
    }
    return gap;
  }

  private static void checkNetwork( String name, String[][] edges, long seed ) throws Exception
  {
    Random rnd = new Random( seed );
    int bad = 0;
    String first = null;
    for ( int t = 0; t < LAYOUTS; ++t ) {
      List< DBlock > data = survey( edges, rnd );
      TDSetting.mLoopClosure = TDSetting.LOOP_CYCLES; // the check of the checker: "cycles" closes every loop
      double cycles = maxLegGap( new TDNum( data, "0", DECL, null ) );
      assertTrue( name + " layout " + t + ": loop closure \"cycles\" leaves a gap " + cycles, cycles < TOL );
      TDSetting.mLoopClosure = TDSetting.LOOP_WEIGHTED;
      double weighted = maxLegGap( new TDNum( data, "0", DECL, null ) );
      if ( ! ( weighted < TOL ) ) {
        ++ bad;
        if ( first == null ) first = String.format( Locale.US, "layout %d: largest gap %.3f m", t, weighted );
      }
    }
    assertTrue( name + ": " + bad + " of " + LAYOUTS + " layouts not closed, first " + first, bad == 0 );
  }

  @Test public void theta()  throws Exception { checkNetwork( "theta",  THETA,  1 ); }
  @Test public void chain()  throws Exception { checkNetwork( "chain",  CHAIN,  2 ); }
  @Test public void prism()  throws Exception { checkNetwork( "prism",  PRISM,  3 ); }
  @Test public void thetas() throws Exception { checkNetwork( "thetas", THETAS, 4 ); }
}
