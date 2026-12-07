package com.topodroid.inport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.topodroid.TDX.TDLevel;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

import org.junit.Before;
import org.junit.Test;

// The Walls (.srv) importer must not crash on common lines it cannot fully read: a local "#Fix" origin,
// a fix whose degree field is not two digits, an unreadable declination, an LRUD block it cannot parse.
// Each such line is skipped and the import is marked partial; the legs are still imported. Invented data.
public class ImportWallsRobustnessTest
{
  @Before public void noAnalytics() throws Exception
  {
    // the parser counts an analytics event; with no Context, mark the build as debug so it is skipped
    Field has = TDLevel.class.getDeclaredField( "hasIsDebug" ); has.setAccessible( true ); has.setBoolean( null, true );
    Field dbg = TDLevel.class.getDeclaredField( "isDebug" );    dbg.setAccessible( true ); dbg.setBoolean( null, true );
  }

  private static ParserWalls parse( String srv ) throws ParserException
  {
    InputStreamReader isr = new InputStreamReader( new ByteArrayInputStream( srv.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
    return new ParserWalls( isr, "buca_esempio.srv", true );
  }

  private static final String LEGS =
    "A1 A2 10.0 120 -5\n" +
    "A2 A3 5.0 200 0\n";

  private static void assertTwoLegs( ParserWalls parser )
  {
    assertEquals( "legs imported", 2, parser.getShots().size() );
    assertEquals( "A1", parser.getShots().get( 0 ).from );
    assertEquals( "A3", parser.getShots().get( 1 ).to );
  }

  @Test public void localOriginFixDoesNotCrash() throws Exception
  {
    // "#Fix A1 0 0 0": the usual local origin of a Walls survey
    ParserWalls parser = parse( "#Fix A1 0 0 0\n" + LEGS );
    assertTwoLegs( parser );
  }

  @Test public void fixWithOneOrThreeDegreeDigitsDoesNotCrash() throws Exception
  {
    ParserWalls parser = parse( "#Fix A1 E8:30:00 N46:10:00 1200\n#Fix A2 W100:20:30 N31:16.75 350\n" + LEGS );
    assertTwoLegs( parser );
    assertEquals( "both lat-long fixes read", 2, parser.mFixes.size() );
    assertEquals( 8.5, parser.mFixes.get( 0 ).lng, 1e-9 );
    assertEquals( 46.0 + 10.0 / 60, parser.mFixes.get( 0 ).lat, 1e-9 );
    assertEquals( "west longitude is negative", -( 100.0 + 20.0 / 60 + 30.0 / 3600 ), parser.mFixes.get( 1 ).lng, 1e-9 );
    assertEquals( 31.0 + 16.75 / 60, parser.mFixes.get( 1 ).lat, 1e-9 );
  }

  @Test public void unreadableDeclinationDoesNotCrash() throws Exception
  {
    ParserWalls parser = parse( "#Units Decl=2:30\n" + LEGS );
    assertTwoLegs( parser );
    assertTrue( "the unreadable directive marks the import partial", parser.isPartial() );
  }

  @Test public void unreadableLrudDoesNotCrash() throws Exception
  {
    ParserWalls parser = parse( "A1 A2 10.0 120 -5 <1,2,x,4>\nA2 A3 5.0 200 0 (\nA3 <\nA3 <1,?,1,1>\n" );
    assertEquals( "legs imported", 2, parser.getShots().size() - countSplays( parser ) );
    assertTrue( parser.isPartial() );
  }

  private static int countSplays( ParserWalls parser )
  {
    int n = 0;
    for ( ParserShot sh : parser.getShots() ) if ( sh.to == null || sh.to.isEmpty() ) ++ n;
    return n;
  }
}
