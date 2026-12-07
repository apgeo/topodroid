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
  private static int mCount = 0; // one survey per export, the database is shared by the tests of the class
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
    return fixLine( fixedStation, jb, new String[][] { { "A0", "A1" }, { "A1", "A2" } } );
  }

  private String fixLine( String fixedStation, boolean jb, String[][] legs )
  {
    TDSetting.TRobotJB = jb;
    // a name no other test class uses: the database file is shared by the test classes of a run
    long sid = mData.setSurvey( "Pestera Inventata Trb " + ( ++ mCount ), SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "setSurvey returned " + sid, sid > 0 );
    ArrayList< ParserShot > shots = new ArrayList<>();
    for ( String[] leg : legs ) shots.add( new ParserShot( leg[0], leg[1], 5.0f, 10.0f, 2.0f, 0.0f, 1, 0, false, false, false, "" ) );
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

  @Test public void topoRobotNamesKeepTheirSeriesAndPoint()
  {
    String line = fixLine( "2.3", false, new String[][] { { "1.0", "1.1" }, { "1.1", "2.1" }, { "2.1", "2.2" }, { "2.2", "2.3" } } );
    assertTrue( "fix on 2.3 must be on 2.3: " + line, line.contains( "450.00\t2\t3\t" ) );
  }

  @Test public void fixOnASecondSeriesStation()
  {
    // A1 has two branches: the second one becomes series 2 (2.1, 2.2)
    String line = fixLine( "B2", false, new String[][] { { "A0", "A1" }, { "A1", "A2" }, { "A1", "B1" }, { "B1", "B2" } } );
    assertTrue( "fix on B2 must not be on 1.0: " + line, ! line.contains( "450.00\t1\t0\t" ) );
    assertTrue( "fix on B2 must be on series 2: " + line, line.contains( "450.00\t2\t" ) );
  }

  @Test public void fixOnAStationWithNoLegStaysOnTheFirstStation()
  {
    String line = fixLine( "Z9", false );
    assertTrue( "fix on a station with no leg stays on 1.0: " + line, line.contains( "450.00\t1\t0\t" ) );
  }
}
