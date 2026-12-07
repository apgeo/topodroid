package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.topodroid.types.PlotType;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// Split survey (shot list -> split, SurveyNewDialog): the plots whose origin is in the moved part go
// to the new survey, and their sketch files (.tdr and its backups) must go to the new survey folder.
// Invented survey, three legs 0-1, 1-2, 2-3; split at leg 1-2; plot "1p" at station 0 stays, plot
// "2p" at station 2 moves.
@RunWith(RobolectricTestRunner.class)
public class DataHelperSplitSurveyTdrTest
{
  private static final String OLD = "Pestera Inventata";
  private static final String NEW = "Pestera Inventata Nord";

  private DataHelper mData;

  @Before public void setUp()
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx ); // TDPath reads the private dir from it when the class loads
    mData = new DataHelper( ctx );
    assertTrue( "database not opened", mData.hasDB() );
  }

  @After public void tearDown() { if ( mData != null ) mData.closeDatabase(); }

  private static File tdr( String survey, String plot, String suffix )
  {
    return new File( TDPath.getSurveyDir( survey ) + "/tdr/" + survey + "-" + plot + ".tdr" + suffix );
  }

  private static void write( File file, String text ) throws IOException
  {
    try ( FileWriter fw = new FileWriter( file ) ) { fw.write( text ); }
  }

  private static String read( File file ) throws IOException
  {
    return new String( Files.readAllBytes( file.toPath() ), StandardCharsets.UTF_8 );
  }

  private long leg( long sid, String from, String to )
  {
    long id = mData.insertManualShot( sid, -1L, 0L, 0L, 5.0, 30.0, -5.0, 0.0, 1L, 0.0, 0L, 0L, 1L );
    assertTrue( "shot insert " + from + "-" + to, id > 0 );
    mData.updateShotName( id, sid, from, to );
    return id;
  }

  private void plot( long sid, String name, String start )
  {
    long pid = mData.insertPlot( sid, -1L, name, PlotType.PLOT_PLAN, 0L, start, "", 0, 0, 1, 0, 0, "", "", 0 );
    assertTrue( "plot insert " + name, pid >= 0 );
  }

  @Test public void splitMovesSketchFilesOfMovedPlots() throws IOException
  {
    long old_sid = mData.setSurvey( OLD, SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "old survey " + old_sid, old_sid > 0 );
    TDPath.setSurveyPaths( OLD );
    leg( old_sid, "0", "1" );
    long split_id = leg( old_sid, "1", "2" );
    leg( old_sid, "2", "3" );
    plot( old_sid, "1p", "0" );
    plot( old_sid, "2p", "2" );
    write( tdr( OLD, "1p", "" ),     "stays" );
    write( tdr( OLD, "2p", "" ),     "sketch" );
    write( tdr( OLD, "2p", ".bck" ),  "backup" );
    write( tdr( OLD, "2p", ".bck0" ), "backup 0" );

    // as SurveyNewDialog does: create the new survey (the current survey paths switch to it), then move the shots
    long new_sid = mData.setSurvey( NEW, SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "new survey " + new_sid, new_sid > 0 );
    TDPath.setSurveyPaths( NEW );
    mData.transferShots( new_sid, old_sid, split_id );

    assertEquals( "plot 2p moved to the new survey", 1, mData.selectAllPlots( new_sid ).size() );
    assertTrue( "sketch of the moved plot not in the new survey folder", tdr( NEW, "2p", "" ).exists() );
    assertEquals( "sketch content", "sketch", read( tdr( NEW, "2p", "" ) ) );
    assertEquals( "backup content", "backup", read( tdr( NEW, "2p", ".bck" ) ) );
    assertEquals( "backup 0 content", "backup 0", read( tdr( NEW, "2p", ".bck0" ) ) );
    assertFalse( "sketch of the moved plot left in the old survey folder", tdr( OLD, "2p", "" ).exists() );
    assertFalse( "backup of the moved plot left in the old survey folder", tdr( OLD, "2p", ".bck" ).exists() );
    assertTrue( "sketch of the plot that stays", tdr( OLD, "1p", "" ).exists() );
  }
}
