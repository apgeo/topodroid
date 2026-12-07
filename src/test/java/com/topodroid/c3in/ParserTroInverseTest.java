package com.topodroid.c3in;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.topodroid.TDX.Cave3DShot;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import org.junit.Test;

// The 3D viewer reads VisualTopo .tro and .trox files itself. VisualTopo marks compass and clino readings
// taken backwards (from the TO station) with "Inv" in the section parameters ("Inv,Dir,Dir" in a .tro Param
// line, SensDir / SensPte / SensLar in a .trox Param); widths measured facing the start of the survey are
// marked "Inv" in the third field. Both files describe the same five legs, each heading 100 degrees and
// going down 5 degrees, read in sections with: compass inverse; clino inverse; both inverse (with a left
// width); widths inverse; all direct. Every leg must be drawn forward, and a left width must lie 90 degrees
// left of the forward leg (10 degrees), or on the other side (190) when the widths are inverse, also in the
// direct section after an inverse one. Same invented data as the import test.
public class ParserTroInverseTest
{
  private static final double DEG = Math.PI / 180;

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

  private static InputStreamReader reader( String text )
  {
    return new InputStreamReader( new ByteArrayInputStream( text.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
  }

  /** @return the angle in degrees, in [0,360) */
  private static double deg360( double rad )
  {
    double d = ( rad / DEG ) % 360;
    return ( d < 0 )? d + 360 : d;
  }

  private static boolean named( String name, String st ) { return name != null && ( name.equals( st ) || name.startsWith( st + "@" ) ); }

  private static Cave3DShot leg( ArrayList< Cave3DShot > shots, String to )
  {
    for ( Cave3DShot sh : shots ) if ( named( sh.to, to ) ) return sh;
    throw new AssertionError( "no leg to " + to + " among " + shots.size() + " shots" );
  }

  private static double leftAt( ArrayList< Cave3DShot > splays, String station )
  {
    for ( Cave3DShot sh : splays ) if ( named( sh.to, station + "-L" ) ) return deg360( sh.ber );
    throw new AssertionError( "no left width at " + station + " among " + splays.size() + " splays" );
  }

  private static void assertForward( ArrayList< Cave3DShot > shots, ArrayList< Cave3DShot > splays )
  {
    String[] what = { "compass inverse", "clino inverse", "both inverse", "widths inverse", "all direct" };
    for ( int k = 0; k < 5; ++k ) {
      Cave3DShot sh = leg( shots, "A" + (k+1) );
      assertEquals( what[k] + ": bearing", 100.0, deg360( sh.ber ), 1e-3 );
      assertEquals( what[k] + ": clino", -5.0, sh.cln / DEG, 1e-3 );
    }
    assertEquals( "left width, compass inverse", 10.0, leftAt( splays, "A3" ), 1e-3 );
    assertEquals( "left width, widths inverse", 190.0, leftAt( splays, "A4" ), 1e-3 );
    assertEquals( "left width, direct section after an inverse one", 10.0, leftAt( splays, "A5" ), 1e-3 );
  }

  @Test public void troInverseSectionIsDrawnForward() throws Exception
  {
    ParserTro parser = new ParserTro( null, reader( TRO ), "buca_esempio.tro" );
    assertForward( parser.getShots(), parser.getSplays() );
  }

  @Test public void troxInverseSectionIsDrawnForward() throws Exception
  {
    ParserTrox parser = new ParserTrox( null, reader( TROX ), "buca_esempio.trox" );
    assertForward( parser.getShots(), parser.getSplays() );
  }

  // the .trox section parameters themselves: grads, a declination applied by VisualTopo ("M"), and a section that
  // asks for the declination without giving one (it must not turn the bearings by the reader's 999 placeholder)
  private static final String TROX_PARAMS =
    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
    "<VisualTopo>\n" +
    "<Mesures>\n" +
    "<Param InstrDist=\"Deca\" UnitDir=\"Gra\" InstrPte=\"Clino\" UnitPte=\"Degd\" SensDir=\"Dir\" SensPte=\"Dir\" SensLar=\"Dir\" DimPt=\"Inc\" Declin=\"0.0000\" DeclinAuto=\"M\">\n" +
    "<Visee Dep=\"A0\" Arr=\"A1\" Long=\"10.00\" Az=\"111.1111\" Pte=\"-5.00\" />\n" +
    "</Param>\n" +
    "<Param InstrDist=\"Deca\" UnitDir=\"Degd\" InstrPte=\"Clino\" UnitPte=\"Degd\" SensDir=\"Dir\" SensPte=\"Dir\" SensLar=\"Dir\" DimPt=\"Inc\" Declin=\"2.0000\" DeclinAuto=\"M\">\n" +
    "<Visee Dep=\"A1\" Arr=\"A2\" Long=\"10.00\" Az=\"98.00\" Pte=\"-5.00\" />\n" +
    "</Param>\n" +
    "<Param InstrDist=\"Deca\" UnitDir=\"Degd\" InstrPte=\"Clino\" UnitPte=\"Degd\" SensDir=\"Dir\" SensPte=\"Dir\" SensLar=\"Dir\" DimPt=\"Inc\" DeclinAuto=\"M\">\n" +
    "<Visee Dep=\"A2\" Arr=\"A3\" Long=\"10.00\" Az=\"100.00\" Pte=\"-5.00\" />\n" +
    "</Param>\n" +
    "</Mesures>\n" +
    "</VisualTopo>\n";

  @Test public void troxSectionParametersAreRead() throws Exception
  {
    ParserTrox parser = new ParserTrox( null, reader( TROX_PARAMS ), "buca_esempio.trox" );
    assertEquals( "grads", 100.0, deg360( leg( parser.getShots(), "A1" ).ber ), 1e-3 );
    assertEquals( "declination", 100.0, deg360( leg( parser.getShots(), "A2" ).ber ), 1e-3 );
    assertEquals( "declination asked but not given", 100.0, deg360( leg( parser.getShots(), "A3" ).ber ), 1e-3 );
  }

  @Test public void troInverseBearingStaysBelow360() throws Exception
  {
    ParserTro parser = new ParserTro( null, reader( TRO ), "buca_esempio.tro" );
    for ( Cave3DShot sh : parser.getShots() ) {
      assertTrue( "bearing of " + sh.to + " out of [0,360): " + ( sh.ber / DEG ), sh.ber >= 0 && sh.ber < 2 * Math.PI );
    }
  }
}
