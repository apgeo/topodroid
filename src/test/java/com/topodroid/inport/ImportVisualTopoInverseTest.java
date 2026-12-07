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

// VisualTopo marks compass and clino readings taken backwards (from the TO station) with "Inv" in the
// section parameters: "Inv,Dir,Dir" etc. in a .tro Param line, SensDir / SensPte / SensLar in a .trox Param.
// Such a leg must come in pointing forward. Both files below describe the same five legs, each heading
// 100 degrees and going down 5 degrees, read in sections with: compass inverse; clino inverse; both inverse
// (with a left width); widths inverse; all direct. A left width lies 90 degrees left of the forward leg
// (10 degrees), or on the other side (190) when the widths are inverse. Invented data.
public class ImportVisualTopoInverseTest
{
  private static final String TRO =
    "Version 5.02\n" +
    "Trou Buca dell Esempio,0.000,0.000,LT93\n" +
    "Entree A0\n" +
    "Param Deca Degd Clino Degd 0.0000 Inv,Dir,Dir Inc Std\n" +
    "A0 A1 10.00 280.00 -5.00 * * * * N I\n" +
    "Param Deca Degd Clino Degd 0.0000 Dir,Inv,Dir Inc Std\n" +
    "A1 A2 10.00 100.00 5.00 * * * * N I\n" +
    "Param Deca Degd Clino Degd 0.0000 Inv,Inv,Dir Inc Std\n" +
    "A2 A3 10.00 280.00 5.00 1.00 * * * N I\n" +
    "Param Deca Degd Clino Degd 0.0000 Dir,Dir,Inv Inc Std\n" +
    "A3 A4 10.00 100.00 -5.00 1.00 * * * N I\n" +
    "Param Deca Degd Clino Degd 0.0000 Dir,Dir,Dir Inc Std\n" +
    "A4 A5 10.00 100.00 -5.00 1.00 * * * N I\n";

  private static String param( String dir, String pte, String lar )
  {
    return "<Param InstrDist=\"Deca\" UnitDir=\"Degd\" InstrPte=\"Clino\" UnitPte=\"Degd\" SensDir=\"" + dir + "\" SensPte=\"" + pte
         + "\" SensLar=\"" + lar + "\" DimPt=\"Inc\" Declin=\"0.0000\" DeclinAuto=\"M\">\n";
  }

  private static final String TROX =
    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
    "<VisualTopo>\n" +
    "<Cavite>\n" +
    "<Nom>Buca dell Esempio</Nom>\n" +
    "</Cavite>\n" +
    "<Mesures>\n" +
    param( "Inv", "Dir", "Dir" ) +
    "<Visee Dep=\"A0\" Arr=\"A1\" Long=\"10.00\" Az=\"280.00\" Pte=\"-5.00\" />\n" +
    "</Param>\n" +
    param( "Dir", "Inv", "Dir" ) +
    "<Visee Dep=\"A1\" Arr=\"A2\" Long=\"10.00\" Az=\"100.00\" Pte=\"5.00\" />\n" +
    "</Param>\n" +
    param( "Inv", "Inv", "Dir" ) +
    "<Visee Dep=\"A2\" Arr=\"A3\" Long=\"10.00\" Az=\"280.00\" Pte=\"5.00\" G=\"1.00\" />\n" +
    "</Param>\n" +
    param( "Dir", "Dir", "Inv" ) +
    "<Visee Dep=\"A3\" Arr=\"A4\" Long=\"10.00\" Az=\"100.00\" Pte=\"-5.00\" G=\"1.00\" />\n" +
    "</Param>\n" +
    param( "Dir", "Dir", "Dir" ) +
    "<Visee Dep=\"A4\" Arr=\"A5\" Long=\"10.00\" Az=\"100.00\" Pte=\"-5.00\" G=\"1.00\" />\n" +
    "</Param>\n" +
    "</Mesures>\n" +
    "</VisualTopo>\n";

  @Before public void noAnalytics() throws Exception
  {
    // the parser counts an analytics event; with no Context, mark the build as debug so it is skipped
    Field has = TDLevel.class.getDeclaredField( "hasIsDebug" ); has.setAccessible( true ); has.setBoolean( null, true );
    Field dbg = TDLevel.class.getDeclaredField( "isDebug" );    dbg.setAccessible( true ); dbg.setBoolean( null, true );
  }

  private static InputStreamReader reader( String text )
  {
    return new InputStreamReader( new ByteArrayInputStream( text.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
  }

  private static void assertForwardLegs( ArrayList< ParserShot > shots )
  {
    ArrayList< ParserShot > legs = new ArrayList<>();
    for ( ParserShot sh : shots ) if ( sh.to != null && ! sh.to.isEmpty() ) legs.add( sh );
    assertEquals( "legs", 5, legs.size() );
    String[] what = { "compass inverse", "clino inverse", "both inverse", "widths inverse", "all direct" };
    for ( int k = 0; k < 5; ++k ) {
      assertEquals( "A" + (k+1), legs.get( k ).to );
      assertEquals( what[k] + ": bearing", 100.0f, legs.get( k ).ber, 0.001f );
      assertEquals( what[k] + ": clino", -5.0f, legs.get( k ).cln, 0.001f );
    }
    assertEquals( "left width, compass inverse", 10.0f, leftAt( shots, "A3" ), 0.001f );
    assertEquals( "left width, widths inverse", 190.0f, leftAt( shots, "A4" ), 0.001f );
    assertEquals( "left width, direct section after an inverse one", 10.0f, leftAt( shots, "A5" ), 0.001f );
  }

  private static float leftAt( ArrayList< ParserShot > shots, String station )
  {
    for ( ParserShot sh : shots ) if ( station.equals( sh.from ) && ( sh.to == null || sh.to.isEmpty() ) ) return sh.ber;
    throw new AssertionError( "no width splay at " + station );
  }

  @Test public void troInverseSectionComesInForward() throws Exception
  {
    ParserVisualTopo parser = new ParserVisualTopo( reader( TRO ), "buca_esempio.tro", true, true, true );
    assertForwardLegs( parser.getShots() );
  }

  @Test public void troxInverseSectionComesInForward() throws Exception
  {
    ParserVisualTopoX parser = new ParserVisualTopoX( reader( TROX ), "buca_esempio.trox", true, true, true );
    assertForwardLegs( parser.getShots() );
  }
}
