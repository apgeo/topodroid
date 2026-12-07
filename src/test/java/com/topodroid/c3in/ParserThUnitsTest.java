package com.topodroid.c3in;

import static org.junit.Assert.assertEquals;

import com.topodroid.TDX.Cave3DShot;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import org.junit.Test;

// The 3D viewer reads a Therion .th file: the "units" command must scale the data lines that follow it in
// the centerline, and "bearing" / "gradient" are Therion names for compass / clino in a "data" line.
// Units end with the centerline. Invented data.
public class ParserThUnitsTest
{
  private static final double DEG = Math.PI / 180;

  private static ParserTh parse( String th ) throws Exception
  {
    InputStreamReader isr = new InputStreamReader( new ByteArrayInputStream( th.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
    return new ParserTh( null, isr, "/sdcard/Documents/buca_esempio.th", ParserTh.TH );
  }

  private static Cave3DShot leg( ParserTh parser, String to )
  {
    ArrayList< Cave3DShot > shots = parser.getShots();
    for ( Cave3DShot sh : shots ) if ( sh.to != null && sh.to.startsWith( to + "@" ) ) return sh;
    throw new AssertionError( "no leg to " + to + " among " + shots.size() + " shots" );
  }

  @Test public void feetAndGradsAsWrittenByTheTherionExport() throws Exception
  {
    ParserTh parser = parse(
      "survey buca_esempio\n" +
      "  centerline\n" +
      "    units length feet\n" +
      "    units compass clino grad\n" +
      "    data normal from to length compass clino\n" +
      "    0 1 32.808 100.0 -10.0\n" +
      "  endcenterline\n" +
      "endsurvey\n" );
    Cave3DShot sh = leg( parser, "1" );
    assertEquals( "length [m]", 10.0, sh.len, 1e-3 );
    assertEquals( "bearing", 90.0 * DEG, sh.ber, 1e-6 );
    assertEquals( "clino", -9.0 * DEG, sh.cln, 1e-6 );
  }

  @Test public void centimetres() throws Exception
  {
    ParserTh parser = parse(
      "survey buca_esempio\n" +
      "  centerline\n" +
      "    units length cm\n" +
      "    data normal from to length compass clino\n" +
      "    0 1 1000 100.0 -10.0\n" +
      "  endcenterline\n" +
      "endsurvey\n" );
    assertEquals( "length [m]", 10.0, leg( parser, "1" ).len, 1e-6 );
  }

  @Test public void bearingAndGradientDataKeywords() throws Exception
  {
    ParserTh parser = parse(
      "survey buca_esempio\n" +
      "  centerline\n" +
      "    data normal from to length bearing gradient\n" +
      "    0 1 10.0 100.0 -10.0\n" +
      "  endcenterline\n" +
      "endsurvey\n" );
    Cave3DShot sh = leg( parser, "1" );
    assertEquals( 10.0, sh.len, 1e-6 );
    assertEquals( 100.0 * DEG, sh.ber, 1e-6 );
    assertEquals( -10.0 * DEG, sh.cln, 1e-6 );
  }

  @Test public void unitsEndWithTheCenterline() throws Exception
  {
    ParserTh parser = parse(
      "survey buca_esempio\n" +
      "  centerline\n" +
      "    units length feet\n" +
      "    data normal from to length compass clino\n" +
      "    0 1 32.808 100.0 -10.0\n" +
      "  endcenterline\n" +
      "  centerline\n" +
      "    data normal from to length compass clino\n" +
      "    1 2 10.0 100.0 -10.0\n" +
      "  endcenterline\n" +
      "endsurvey\n" );
    assertEquals( "feet leg [m]", 10.0, leg( parser, "1" ).len, 1e-3 );
    assertEquals( "next centerline is in metres again", 10.0, leg( parser, "2" ).len, 1e-6 );
  }
}
