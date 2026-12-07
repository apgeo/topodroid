package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

// Fixed-point coordinates in DD.MM.SS: the sign must survive for -1 < x < 0 (degrees part "0"),
// both when the value is written and when the text is read back (FixedDialog does both on Save).
// Invented coordinates.
public class FixedInfoDdmmssTest
{
  private static final double TOL = 1.0e-5; // 0.01 arc-second is 2.8e-6 degrees

  @Test
  public void formatKeepsSignBelowOneDegree()
  {
    assertEquals( "-0°45'00.00\"", FixedInfo.double2ddmmss( -0.75 ) );
    assertEquals( "-0°00'36.00\"", FixedInfo.double2ddmmss( -0.01 ) );
  }

  @Test
  public void formatUnchangedElsewhere()
  {
    assertEquals( "0°45'00.00\"",   FixedInfo.double2ddmmss( 0.75 ) );
    assertEquals( "-1°30'00.00\"",  FixedInfo.double2ddmmss( -1.5 ) );
    assertEquals( "12°15'36.00\"",  FixedInfo.double2ddmmss( 12.26 ) );
    assertEquals( "-12°15'36.00\"", FixedInfo.double2ddmmss( -12.26 ) );
  }

  @Test
  public void parseKeepsSignOfMinusZeroDegrees()
  {
    assertEquals( -0.75, FixedInfo.string2double( "-0°45'00.00\"" ), TOL );
    assertEquals( -0.75, FixedInfo.string2double( "-0:45:00" ), TOL );
    assertEquals( -0.75, FixedInfo.string2double( "-0 45 00" ), TOL );
    assertEquals(  0.75, FixedInfo.string2double( "0:45:00" ), TOL );
    assertEquals( -1.5,  FixedInfo.string2double( "-1:30:00" ), TOL );
    assertEquals( -0.75, FixedInfo.string2double( "-0.75" ), TOL );
  }

  @Test
  public void roundTrip()
  {
    double[] values = { -0.999, -0.75, -0.5, -0.01, 0.01, 0.5, -1.25, 1.25, 45.5, -45.5, -179.9 };
    for ( double x : values ) {
      String s = FixedInfo.double2ddmmss( x );
      assertEquals( x + " written as " + s, x, FixedInfo.string2double( s ), TOL );
    }
  }
}
