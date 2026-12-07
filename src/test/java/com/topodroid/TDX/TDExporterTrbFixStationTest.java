package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.topodroid.inport.ParserShot;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.TDStatus;

import java.io.BufferedWriter;
import java.io.StringWriter;
import java.util.ArrayList;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// TopoRobot export: the "-5" line ties the GPS fix to a TopoRobot station (series, point). The export
// renumbers the stations (A0 -> 1.0, A1 -> 1.1, A2 -> 1.2 here), and the fix line must name the station the
// fix is on in that numbering, not always 1.0. Invented survey and invented coordinates.
@RunWith(RobolectricTestRunner.class)
public class TDExporterTrbFixStationTest
{
  private DataHelper mData;
  private boolean mJB;

  @Before public void setUp()
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx );
    mData = new DataHelper( ctx );
    assertTrue( "database not opened", mData.hasDB() );
    mJB = TDSetting.TRobotJB;
  }

  @After public void tearDown()
  {
    TDSetting.TRobotJB = mJB;
    if ( mData != null ) mData.closeDatabase();
  }

  /** @return the -5 line of the TopoRobot export of an invented survey with a fix on the given station */
  private String fixLine( String fixedStation, boolean jb )
  {
    TDSetting.TRobotJB = jb;
    long sid = mData.setSurvey( "Pestera Inventata " + fixedStation + ( jb ? " jb" : "" ), SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "setSurvey returned " + sid, sid > 0 );
    ArrayList< ParserShot > shots = new ArrayList<>();
    shots.add( new ParserShot( "A0", "A1", 5.0f, 10.0f,  2.0f, 0.0f, 1, 0, false, false, false, "" ) );
    shots.add( new ParserShot( "A1", "A2", 4.0f, 20.0f, -3.0f, 0.0f, 1, 0, false, false, false, "" ) );
    mData.insertImportShots( sid, 1, shots );
    long fid = mData.insertFixed( sid, -1L, fixedStation, 10.0, 45.0, 500.0, 450.0, "", TDStatus.NORMAL, 0, 0.0, 0.0 );
    assertTrue( "insertFixed returned " + fid, fid >= 0 );
    SurveyInfo info = mData.selectSurveyInfo( sid );
    StringWriter out = new StringWriter();
    int ret = TDExporter.exportSurveyAsTrb( new BufferedWriter( out ), sid, mData, info, "pestera_inventata", -1L );
    assertEquals( "trb export failed", 1, ret );
    for ( String line : out.toString().split( "[\r\n]+" ) ) if ( line.trim().startsWith( "-5" ) ) return line;
    throw new AssertionError( "no -5 line in\n" + out );
  }

  @Test public void fixOnSecondStationNamesItsTopoRobotStation()
  {
    String line = fixLine( "A1", false );
    assertTrue( "fix on A1 must be on 1.1: " + line, line.contains( "450.00\t1\t1\t" ) );
  }

  @Test public void fixOnLastStationNamesItsTopoRobotStationJB()
  {
    String line = fixLine( "A2", true );
    assertTrue( "fix on A2 must be on 1.2: " + line, line.contains( "450.00\t1\t2\t" ) );
  }

  @Test public void fixOnFirstStationStaysOnTheFirstStation()
  {
    String line = fixLine( "A0", false );
    assertTrue( "fix on A0 must be on 1.0: " + line, line.contains( "450.00\t1\t0\t" ) );
  }
}
