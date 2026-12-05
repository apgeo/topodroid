package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

// "Reduce" (decimation) of a sketch line must leave a consistent doubly-linked list of points:
// every kept point's mPrev is the kept point before it, the count matches, first/last are kept.
// Invented straight line: point k is at ( k, 0 ).
public class DrawingPointLinePathReduceTest
{
  private static final int GUARD = 1000; // a walk longer than this means a cycle

  private static DrawingPointLinePath line( int n )
  {
    DrawingPointLinePath line = new DrawingPointLinePath( DrawingPath.DRAWING_PATH_LINE, true, false, 0 );
    line.addStartPoint( 0, 0 );
    for ( int k = 1; k < n; ++k ) line.addPoint( k, 0 );
    return line;
  }

  // walk forward and backward, check the links both ways, and return the x of the points in order
  private static float[] checkLinks( DrawingPointLinePath line )
  {
    LinePoint first = line.first();
    LinePoint last  = line.last();
    assertNull( "first point has a predecessor", first.mPrev );
    assertNull( "last point has a successor", last.mNext );

    float[] xs = new float[ GUARD ];
    int n = 0;
    LinePoint lp = first;
    for ( ; lp.mNext != null; lp = lp.mNext ) {
      assertTrue( "forward walk does not end", n < GUARD );
      xs[ n++ ] = lp.x;
      LinePoint back = lp.mNext.mPrev;
      assertSame( "point at x=" + lp.mNext.x + " links back to " + ( back == null ? "null" : "x=" + back.x ) + " instead of x=" + lp.x, lp, back );
    }
    xs[ n++ ] = lp.x;
    assertSame( "forward walk does not end at the last point", last, lp );
    assertEquals( "size() vs forward count", n, line.size() );

    int m = 1;
    for ( lp = last; lp.mPrev != null; lp = lp.mPrev ) {
      assertTrue( "backward walk does not end (point x=" + lp.x + " is its own predecessor: " + ( lp.mPrev == lp ) + ")", m < GUARD );
      ++ m;
    }
    assertSame( "backward walk does not end at the first point", first, lp );
    assertEquals( "backward count vs forward count", n, m );

    float[] ret = new float[ n ];
    System.arraycopy( xs, 0, ret, 0, n );
    return ret;
  }

  private static void assertXs( float[] expected, float[] actual )
  {
    assertEquals( "number of points", expected.length, actual.length );
    for ( int k = 0; k < expected.length; ++k ) assertEquals( "x of point " + k, expected[k], actual[k], 0.0f );
  }

  @Test( timeout = 10000 )
  public void reduceOddCountKeepsEveryOtherPointAndLinks()
  {
    DrawingPointLinePath line = line( 9 );
    line.makeReduce( 1, 2 );
    assertXs( new float[] { 0, 2, 4, 6, 8 }, checkLinks( line ) );
  }

  @Test( timeout = 10000 )
  public void reduceEvenCountKeepsLastPointAndLinks()
  {
    DrawingPointLinePath line = line( 8 );
    line.makeReduce( 1, 2 );
    assertXs( new float[] { 0, 2, 4, 6, 7 }, checkLinks( line ) );
  }

  @Test( timeout = 10000 )
  public void reduceTwiceKeepsOneEveryFourAndLinks()
  {
    DrawingPointLinePath line = line( 9 );
    line.makeReduce( 2, 2 );
    assertXs( new float[] { 0, 4, 8 }, checkLinks( line ) );
  }

  @Test( timeout = 10000 )
  public void reversedReducedLineTerminatesAndLinks()
  {
    DrawingPointLinePath line = line( 9 );
    line.makeReduce( 1, 2 );
    checkLinks( line ); // reversePath() would loop forever on a self-linked point
    line.reversePath();
    assertXs( new float[] { 8, 6, 4, 2, 0 }, checkLinks( line ) );
  }

  @Test( timeout = 10000 )
  public void deletingPointOfReducedLineKeepsTheRest()
  {
    DrawingPointLinePath line = line( 9 );
    line.makeReduce( 1, 2 );
    LinePoint mid = line.first().mNext.mNext; // x = 4
    assertEquals( 4.0f, mid.x, 0.0f );
    line.remove( mid );
    assertXs( new float[] { 0, 2, 6, 8 }, checkLinks( line ) );
  }
}
