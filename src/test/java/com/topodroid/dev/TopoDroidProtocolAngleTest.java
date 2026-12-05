package com.topodroid.dev;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

// DistoX packets carry angles as 16-bit fractions of a turn: azimuth/roll 0x8000 = 180 deg,
// clino/dip 0x4000 = 90 deg. Invented packets, no survey data.
public class TopoDroidProtocolAngleTest
{
  private static final double EPS = 1e-9;

  private static byte[] packet( int type, int d, int b, int c, int r )
  {
    return new byte[] { (byte)type, (byte)(d & 0xff), (byte)((d >> 8) & 0xff),
                        (byte)(b & 0xff), (byte)((b >> 8) & 0xff),
                        (byte)(c & 0xff), (byte)((c >> 8) & 0xff), (byte)r };
  }

  private static TopoDroidProtocol x310()
  {
    return new TopoDroidProtocol( new Device( "00:00:00:00:00:00", "X310", 0, 0, "X310", null ), null );
  }

  @Test public void dataPacketAzimuthAndClinoUseExactScale()
  {
    TopoDroidProtocol p = x310();
    p.handlePacket( packet( 0x01, 1234, 0x4000, 0x2000, 0 ) );
    assertEquals( 1.234, p.mDistance, EPS );
    assertEquals( 90.0,  p.mBearing,  EPS );
    assertEquals( 45.0,  p.mClino,    EPS );

    p.handlePacket( packet( 0x01, 1000, 0xC000, 0x10000 - 0x2000, 0 ) );
    assertEquals( 270.0, p.mBearing, EPS );
    assertEquals( -45.0, p.mClino,   EPS );

    p.handlePacket( packet( 0x01, 1000, 0xFFFF, 0x4000, 0 ) );
    assertEquals( 360.0 * 0xFFFF / 0x10000, p.mBearing, EPS );
    assertEquals( 90.0, p.mClino, EPS );
  }

  @Test public void vectorPacketDipAndRollUseExactScale()
  {
    TopoDroidProtocol p = x310();
    p.handlePacket( packet( 0x01, 1000, 0, 0, 0x40 ) );   // sets the roll high byte for the vector packet
    p.handlePacket( packet( 0x04, 0, 0, 0x10000 - 0x1000, 0x00 ) );
    assertEquals( -22.5, p.mDip, EPS );
    assertEquals( 90.0,  p.mRoll, EPS );                   // 0x4000 * 180 / 0x8000
  }
}
