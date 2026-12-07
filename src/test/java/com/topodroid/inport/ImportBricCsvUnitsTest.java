package com.topodroid.inport;

import static org.junit.Assert.assertEquals;

import com.topodroid.TDX.TDLevel;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

import org.junit.Before;
import org.junit.Test;

// The BRIC CSV import reads the units from the header line: distance in feet, clino in grads.
// The header has a space after each comma. Invented data: one shot of 32.808 ft (10 m), clino -10 grads.
public class ImportBricCsvUnitsTest
{
  private static final String HEADER_FEET_GRADS =
    "Time, Posix-Time, Index, Distance (feet), Azimuth (degrees), Inclination (grads), Dip (degrees), Roll (degrees), Temperature (C), Measurement type, Error log\n";
  private static final String HEADER_METERS_DEGREES =
    "Time, Posix-Time, Index, Distance (meters), Azimuth (degrees), Inclination (degrees), Dip (degrees), Roll (degrees), Temperature (C), Measurement type, Error log\n";

  @Before public void noAnalytics() throws Exception
  {
    // the parser counts an analytics event; with no Context, mark the build as debug so it is skipped
    Field has = TDLevel.class.getDeclaredField( "hasIsDebug" ); has.setAccessible( true ); has.setBoolean( null, true );
    Field dbg = TDLevel.class.getDeclaredField( "isDebug" );    dbg.setAccessible( true ); dbg.setBoolean( null, true );
  }

  private static ParserShot parseOne( String csv ) throws ParserException
  {
    InputStreamReader isr = new InputStreamReader( new ByteArrayInputStream( csv.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
    ParserBricCsv parser = new ParserBricCsv( isr, "buca_esempio.csv" );
    assertEquals( "shots", 1, parser.getShots().size() );
    return parser.getShots().get( 0 );
  }

  @Test public void feetAndGradsAreConverted() throws Exception
  {
    ParserShot sh = parseOne( HEADER_FEET_GRADS + "2023-07-01 10:00:00, 1688205600, 1, 32.808, 100.0, -10.0, 60.0, 0.0, 12.0, 0, 0\n" );
    assertEquals( "length [m]", 10.0f, sh.len, 0.001f );
    assertEquals( "azimuth [deg]", 100.0f, sh.ber, 0.001f );
    assertEquals( "clino [deg]", -9.0f, sh.cln, 0.001f );
  }

  @Test public void metersAndDegreesStayAsTheyAre() throws Exception
  {
    ParserShot sh = parseOne( HEADER_METERS_DEGREES + "2023-07-01 10:00:00, 1688205600, 1, 10.0, 100.0, -10.0, 60.0, 0.0, 12.0, 0, 0\n" );
    assertEquals( 10.0f, sh.len, 0.001f );
    assertEquals( 100.0f, sh.ber, 0.001f );
    assertEquals( -10.0f, sh.cln, 0.001f );
  }
}
