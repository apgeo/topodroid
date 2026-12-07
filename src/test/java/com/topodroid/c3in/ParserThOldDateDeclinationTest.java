package com.topodroid.c3in;

import static org.junit.Assert.assertEquals;

import com.topodroid.TDX.Cave3DShot;
import com.topodroid.c3db.DBlock;
import com.topodroid.c3db.DataHelper;
import com.topodroid.c3db.SurveyFixed;
import com.topodroid.c3db.SurveyInfo;
import com.topodroid.mag.WorldMagneticModel;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

// The 3D viewer shows a survey from the database. When the survey has no declination it is computed from the
// survey date and the first fixed point; the magnetic models start in 2000, so for an older date there is none.
// The survey must still open (declination 0), not crash. Invented survey, no database.
public class ParserThOldDateDeclinationTest
{
  /** one survey with a 1998 date, no declination, one fixed point and one leg */
  static class FakeC3Data extends DataHelper
  {
    FakeC3Data() { super( null, "/nonexistent/distox14.sqlite", 1 ); }
    @Override public SurveyInfo getSurveyInfo( String name )
    {
      SurveyInfo info = new SurveyInfo();
      info.id = 1;
      info.name = name;
      info.date = "1998.07.12";
      info.declination = SurveyInfo.DECLINATION_MAX + 360; // not set
      return info;
    }
    @Override public List< DBlock > getSurveyShots( long sid, long status )
    {
      ArrayList< DBlock > ret = new ArrayList<>();
      ret.add( new DBlock( 1, sid, 0, "1", "2", 10.0, 100.0, -5.0, 0 ) );
      return ret;
    }
    @Override public List< SurveyFixed > getSurveyFixeds( long sid )
    {
      SurveyFixed fx = new SurveyFixed( "1" );
      fx.mLongitude = 11.0;
      fx.mLatitude  = 46.0;
      fx.mEllipAlt  = 1250.0;
      fx.mGeoidAlt  = 1200.0;
      ArrayList< SurveyFixed > ret = new ArrayList<>();
      ret.add( fx );
      return ret;
    }
  }

  @Before public void noGeoidFile() throws Exception
  {
    // the magnetic model loads the geoid table from the app assets once; give it an (unused) table instead
    Field buf = WorldMagneticModel.class.getDeclaredField( "mGeoidHeightBuffer" );
    buf.setAccessible( true );
    if ( buf.get( null ) == null ) buf.set( null, new float[ 1 ] );
  }

  @Test public void surveyDatedBefore2000Opens() throws Exception
  {
    String th =
      "survey buca_esempio\n" +
      "  centerline\n" +
      "    data normal from to length compass clino\n" +
      "    0 1 5.0 200.0 0.0\n" +
      "  endcenterline\n" +
      "endsurvey\n";
    InputStreamReader isr = new InputStreamReader( new ByteArrayInputStream( th.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
    ParserTh parser = new ParserTh( null, isr, "/sdcard/Documents/buca_esempio.th", ParserTh.TH );
    parser.mC3Data = new FakeC3Data();

    Method readSurvey = ParserTh.class.getDeclaredMethod( "readSurvey", String.class, String.class, boolean.class, double.class, int.class, PrintWriter.class );
    readSurvey.setAccessible( true );
    int res = (Integer)readSurvey.invoke( parser, "pestera_inventata", "", false, 0.0, 0, null );
    assertEquals( "readSurvey result", ParserTh.SUCCESS, res );

    Cave3DShot leg = null;
    for ( Cave3DShot sh : parser.getShots() ) if ( sh.to != null && sh.to.startsWith( "2@" ) ) leg = sh;
    assertEquals( "leg bearing with declination 0", 100.0 * Math.PI / 180, leg.ber, 1e-6 );
  }
}
