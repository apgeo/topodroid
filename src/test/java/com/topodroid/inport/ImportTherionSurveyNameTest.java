package com.topodroid.inport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.topodroid.TDX.DataHelper;
import com.topodroid.TDX.MainWindow;
import com.topodroid.TDX.TDLevel;
import com.topodroid.TDX.TopoDroidApp;

import android.content.res.AssetManager;
import android.content.res.Resources;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

// The Therion import names the new survey after the file. The "survey already exists" check must look
// at that same name, otherwise a re-import merges into the existing survey. Invented data, no DB.
public class ImportTherionSurveyNameTest
{
  // the file is "pestera_inventata.th", the survey block inside it is "pestera_main"
  private static final String TH =
    "survey pestera_main\n" +
    "  centreline\n" +
    "    data normal from to length compass clino\n" +
    "    0 1 5.00 120.0 -10.0\n" +
    "    1 2 4.50 200.0  -5.0\n" +
    "  endcentreline\n" +
    "endsurvey\n";

  /** survey table with only names; records which name was created */
  static class FakeData extends DataHelper
  {
    final Set< String > names = new HashSet<>();
    final ArrayList< String > created = new ArrayList<>();
    FakeData() { super( null ); }
    @Override public boolean hasSurveyName( String name ) { return name != null && names.contains( name ); }
    @Override public boolean updateSurveyDayAndComment( long id, String date, String comment ) { return true; }
    @Override public boolean updateSurveyTeam( long id, String team ) { return true; }
    @Override public boolean updateSurveyInitStation( long id, String station ) { return true; }
    @Override public boolean updateSurveyDeclination( long id, double decl ) { return true; }
    @Override public long insertImportShots( long sid, long id, ArrayList< ParserShot > shots ) { return id + shots.size(); }
    @Override public boolean insertStation( long sid, String name, String comment, long flag, String presentation, String code ) { return true; }
  }

  static class FakeApp extends TopoDroidApp
  {
    final FakeData data;
    FakeApp( FakeData data ) { this.data = data; }
    @Override public long setSurveyFromName( String name, int datamode, boolean update, boolean all_info )
    {
      data.created.add( name );
      data.names.add( name );
      return 7L;
    }
  }

  static class FakeMain extends MainWindow
  {
    final TopoDroidApp app;
    FakeMain( TopoDroidApp app ) { this.app = app; }
    @Override public TopoDroidApp getApp() { return app; }
    @SuppressWarnings("deprecation")
    @Override public Resources getResources() { return new Resources( (AssetManager)null, null, null ); } // only for the progress dialog text
  }

  private DataHelper saved;

  @Before public void noAnalytics() throws Exception
  {
    // the parser counts an analytics event; with no Context, mark the build as debug so it is skipped
    Field has = TDLevel.class.getDeclaredField( "hasIsDebug" ); has.setAccessible( true ); has.setBoolean( null, true );
    Field dbg = TDLevel.class.getDeclaredField( "isDebug" );    dbg.setAccessible( true ); dbg.setBoolean( null, true );
  }

  @After public void restore() { TopoDroidApp.mData = saved; }

  private long importTh( FakeData data, String filename )
  {
    saved = TopoDroidApp.mData;
    TopoDroidApp.mData = data;
    ImportTherionTask task = new ImportTherionTask( new FakeMain( new FakeApp( data ) ) );
    task.isr = new InputStreamReader( new ByteArrayInputStream( TH.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
    return task.doInBackground( filename, filename, "/sdcard/Documents/" + filename + ".th" );
  }

  @Test public void newSurveyIsNamedAfterTheFile()
  {
    FakeData data = new FakeData();
    long sid = importTh( data, "pestera_inventata" );
    assertEquals( 7L, sid );
    assertEquals( 1, data.created.size() );
    assertEquals( "pestera_inventata", data.created.get( 0 ) );
  }

  @Test public void existingSurveyWithTheFileNameIsRefused()
  {
    FakeData data = new FakeData();
    data.names.add( "pestera_inventata" ); // first import, or a survey made by hand with this name
    long sid = importTh( data, "pestera_inventata" );
    assertEquals( "import into an existing survey must be refused", -1L, sid );
    assertTrue( "no survey must be opened for writing, got " + data.created, data.created.isEmpty() );
  }

  @Test public void surveyIdInsideTheFileDoesNotBlockTheImport()
  {
    FakeData data = new FakeData();
    data.names.add( "pestera_main" ); // an unrelated survey that happens to have the id used in the file
    long sid = importTh( data, "pestera_inventata" );
    assertEquals( 7L, sid );
    assertEquals( "pestera_inventata", data.created.get( 0 ) );
  }
}
