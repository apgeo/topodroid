package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

// The Tripod and Backsight station policies tell a forward leg from a backward one with
// DistoXStationName.isLessOrEqual( from, to ): it must follow the order incrementName produces,
// also when the trailing number gains a digit (A9 -> A10, 1.9 -> 1.10, A99 -> A100).
public class DistoXStationNameCompareTest
{
  private static void check( String lhs, String rhs, boolean expected )
  {
    assertEquals( "isLessOrEqual( " + lhs + ", " + rhs + " )", expected, DistoXStationName.isLessOrEqual( lhs, rhs ) );
  }

  @Test
  public void prefixedNamesAcrossADigit()
  {
    check( "A9",  "A10",  true );
    check( "A10", "A9",   false );
    check( "A99", "A100", true );
    check( "A100", "A99", false );
  }

  @Test
  public void dottedNamesAcrossADigit()
  {
    check( "1.9",  "1.10", true );
    check( "1.10", "1.9",  false );
    check( "2.99", "2.100", true );
  }

  @Test
  public void incrementIsAlwaysGreater()
  {
    String[] starts = { "A0", "1.0", "0", "B.98" };
    for ( String name : starts ) {
      for ( int k = 0; k < 120; ++k ) {
        String next = DistoXStationName.incrementName( name );
        check( name, next, true );
        check( next, name, false );
        name = next;
      }
    }
  }

  @Test
  public void unchangedCases()
  {
    check( "9",  "10", true );
    check( "10", "9",  false );
    check( "A1", "A2", true );
    check( "A2", "A1", false );
    check( "A1", "A1", true );
    check( "A1", "B1", true );
    check( "B1", "A1", false );
    check( "",   "A1", true );
    check( "A1", "",   false );
  }
}
