package com.topodroid.inport;

import static org.junit.Assert.assertEquals;

import com.topodroid.TDX.TDLevel;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

// The TopoRobot import applies the trip declination to the azimuths (and then stores the survey with
// declination 0). It must rotate every leg of a series, not only the first one. Invented data.
// Robolectric only for android.util.ArraySet, which the parser uses for the team names.
@RunWith(RobolectricTestRunner.class)
public class ImportTopoRobotDeclinationTest
{
  // one trip with declination 2.00, code 1 in degrees, one series of three legs after the point-0 line
  private static final String TEXT =
    "    -6     1   1   1   1 Buca dell Esempio\n" +
    "    -2     1   1   1   1 01/07/23 Ion Pop 1   2.00   0   1\n" +
    "    -1     1   1   1   1  360.00  360.00    0.10    1.00    1.00  100.00  100.00\n" +
    "     1    -1   1   1   1       1       0       1       3       3       3       0\n" +
    "     1     0   1   1   1    0.00    0.00    0.00    0.00    0.00    0.00    0.00\n" +
    "     1     1   1   1   1   10.00  100.00   -5.00    0.00    0.00    0.00    0.00\n" +
    "     1     2   1   1   1   10.00  100.00   -5.00    0.00    0.00    0.00    0.00\n" +
    "     1     3   1   1   1    8.00  200.00    0.00    0.00    0.00    0.00    0.00\n";

  @Before public void noAnalytics() throws Exception
  {
    // the parser counts an analytics event; with no Context, mark the build as debug so it is skipped
    Field has = TDLevel.class.getDeclaredField( "hasIsDebug" ); has.setAccessible( true ); has.setBoolean( null, true );
    Field dbg = TDLevel.class.getDeclaredField( "isDebug" );    dbg.setAccessible( true ); dbg.setBoolean( null, true );
  }

  @Test public void declinationIsAppliedToEveryLeg() throws Exception
  {
    InputStreamReader isr = new InputStreamReader( new ByteArrayInputStream( TEXT.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
    ParserTopoRobot parser = new ParserTopoRobot( isr, "buca_esempio.text", true ); // apply declination
    ArrayList< ParserShot > legs = new ArrayList<>();
    for ( ParserShot sh : parser.getShots() ) if ( sh.to != null && ! sh.to.isEmpty() ) legs.add( sh );
    assertEquals( "legs", 3, legs.size() );
    assertEquals( "1.1", legs.get( 0 ).to );
    assertEquals( "first leg azimuth", 102.0f, legs.get( 0 ).ber, 0.001f );
    assertEquals( "second leg azimuth", 102.0f, legs.get( 1 ).ber, 0.001f );
    assertEquals( "third leg azimuth", 202.0f, legs.get( 2 ).ber, 0.001f );
    assertEquals( "declination is stored as already applied", 0.0f, parser.mDeclination, 0.0f );
  }
}
