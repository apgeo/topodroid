package com.topodroid.c3in;

import static org.junit.Assert.assertEquals;

import com.topodroid.TDX.Cave3DShot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

// Survex .3d v8: record 0x12 (DATE, short range) is <date1: 2-byte little-endian><datespan: 1 unsigned byte>,
// with date2 = date1 + datespan + 1 (Survex doc/3dformat.htm, src/img.c). The records after it must be read
// from the right byte. Invented model: a move to the origin, a dated range, two legs of 10 m.
public class Parser3dDateSpanTest
{
  private static void int32( ByteArrayOutputStream out, int v )
  {
    out.write( v & 0xff ); out.write( (v >> 8) & 0xff ); out.write( (v >> 16) & 0xff ); out.write( (v >> 24) & 0xff );
  }

  private static byte[] model( boolean with_date_range )
  {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] header = "Survex 3D Image File\nv8\nBuca dell Esempio\n\n@1688205600\n".getBytes( StandardCharsets.US_ASCII );
    out.write( header, 0, header.length );
    out.write( 0x00 );                                     // file-wide flags
    out.write( 0x0f ); int32( out, 0 ); int32( out, 0 ); int32( out, 0 );       // MOVE to 0,0,0
    if ( with_date_range ) {
      out.write( 0x12 ); out.write( 0x2c ); out.write( 0x5b ); out.write( 0x02 ); // DATE day 23340, span byte 2 (to day 23343)
    }
    out.write( 0x60 ); int32( out, 1000 ); int32( out, 0 ); int32( out, 0 );    // LINE (label unchanged) to 10 m east [cm]
    out.write( 0x60 ); int32( out, 1000 ); int32( out, 1000 ); int32( out, 0 ); // LINE to 10 m north of that
    return out.toByteArray();
  }

  private static Parser3d parse( byte[] bytes ) throws Exception
  {
    return new Parser3d( null, new DataInputStream( new ByteArrayInputStream( bytes ) ), "buca_esempio.3d" );
  }

  private static void assertTwoLegs( Parser3d parser )
  {
    assertEquals( "legs", 2, parser.getShots().size() );
    for ( Cave3DShot sh : parser.getShots() ) assertEquals( "leg length [m]", 10.0, sh.len, 1e-6 );
  }

  @Test public void modelWithoutDateRange() throws Exception
  {
    assertTwoLegs( parse( model( false ) ) );
  }

  @Test public void recordsAfterShortDateRangeAreReadInStep() throws Exception
  {
    assertTwoLegs( parse( model( true ) ) );
  }
}
