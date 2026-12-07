package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import com.topodroid.inport.ParserShot;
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

// TopoRobot export of a survey whose GPS fix is on a station with a non-numeric name ("A0"):
// the export must be written, with the fix line, instead of throwing NumberFormatException.
// Invented survey and invented coordinates.
@RunWith(RobolectricTestRunner.class)
public class TDExporterTrbFixedNameTest
{
  private DataHelper mData;

  @Before public void setUp()
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx );
    mData = new DataHelper( ctx );
    assertTrue( "database not opened", mData.hasDB() );
  }

  @After public void tearDown() { if ( mData != null ) mData.closeDatabase(); }

  private String exportTrb( String fixedStation )
  {
    long sid = mData.setSurvey( "Buca dell'Esempio " + fixedStation, SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "setSurvey returned " + sid, sid > 0 );
    ArrayList< ParserShot > shots = new ArrayList<>();
    shots.add( new ParserShot( "A0", "A1", 5.0f, 10.0f,  2.0f, 0.0f, 1, 0, false, false, false, "" ) );
    shots.add( new ParserShot( "A1", "A2", 4.0f, 20.0f, -3.0f, 0.0f, 1, 0, false, false, false, "" ) );
    mData.insertImportShots( sid, 1, shots );
    long fid = mData.insertFixed( sid, -1L, fixedStation, 10.0, 45.0, 500.0, 450.0, "", TDStatus.NORMAL, 0, 0.0, 0.0 );
    assertTrue( "insertFixed returned " + fid, fid >= 0 );
    SurveyInfo info = mData.selectSurveyInfo( sid );
    StringWriter out = new StringWriter();
    try {
      int ret = TDExporter.exportSurveyAsTrb( new BufferedWriter( out ), sid, mData, info, "buca_esempio", -1L );
      assertEquals( "trb export failed", 1, ret );
    } catch ( NumberFormatException e ) {
      fail( "trb export threw " + e );
    }
    return out.toString();
  }

  @Test public void fixOnNonNumericStationIsExported()
  {
    String trb = exportTrb( "A0" );
    assertTrue( "fix line missing:\n" + trb, trb.contains( "10.0000000\t45.0000000\t450.00" ) );
  }
}
