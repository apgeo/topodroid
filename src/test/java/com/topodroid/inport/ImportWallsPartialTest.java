package com.topodroid.inport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.topodroid.TDX.DataHelper;
import com.topodroid.TDX.TDLevel;
import com.topodroid.TDX.TopoDroidApp;

import android.os.ParcelFileDescriptor;

import java.io.ByteArrayInputStream;
import java.io.FileDescriptor;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

// A Walls (.srv) file with lines the importer skips (here an unsupported "#Segment" directive) is imported
// as partial by the parser; the import task must pass that on, so that the caver gets the "partial import"
// warning. A file with nothing skipped imports without the warning. Invented data, no DB.
public class ImportWallsPartialTest
{
  private static final String LEGS =
    "A1 A2 10.0 120 -5\n" +
    "A2 A3 5.0 200 0\n";

  /** the task reads its own reader, set below; the descriptor is only dup'ed by the constructor */
  static class FakePfd extends ParcelFileDescriptor
  {
    FakePfd() { super( (ParcelFileDescriptor)null ); }
    @Override public ParcelFileDescriptor dup() { return this; }
    @Override public FileDescriptor getFileDescriptor() { return FileDescriptor.in; }
  }

  private DataHelper saved;

  @Before public void noAnalytics() throws Exception
  {
    // the parser counts an analytics event; with no Context, mark the build as debug so it is skipped
    Field has = TDLevel.class.getDeclaredField( "hasIsDebug" ); has.setAccessible( true ); has.setBoolean( null, true );
    Field dbg = TDLevel.class.getDeclaredField( "isDebug" );    dbg.setAccessible( true ); dbg.setBoolean( null, true );
  }

  @After public void restore() { TopoDroidApp.mData = saved; }

  private ImportWallsTask importSrv( String srv )
  {
    ImportTherionSurveyNameTest.FakeData data = new ImportTherionSurveyNameTest.FakeData();
    saved = TopoDroidApp.mData;
    TopoDroidApp.mData = data;
    ImportWallsTask task = new ImportWallsTask( new ImportTherionSurveyNameTest.FakeMain( new ImportTherionSurveyNameTest.FakeApp( data ) ), new FakePfd() );
    task.isr = new InputStreamReader( new ByteArrayInputStream( srv.getBytes( StandardCharsets.UTF_8 ) ), StandardCharsets.UTF_8 );
    long sid = task.doInBackground( "pestera_inventata" );
    assertEquals( "survey not created", 7L, sid );
    return task;
  }

  @Test public void skippedLineMarksTheImportPartial()
  {
    ImportWallsTask task = importSrv( "#Segment /Galleria\n" + LEGS );
    assertTrue( "partial import not reported to the task", task.mPartial );
  }

  @Test public void completeFileIsNotPartial()
  {
    ImportWallsTask task = importSrv( LEGS );
    assertFalse( "complete import reported as partial", task.mPartial );
  }

  // the header TopoDroid's own Walls export writes: the parser does not know "Meters" nor "A=Degrees" and marks the
  // import partial, so the warning shows on the re-import of TopoDroid's own files. This case documents that, and
  // is expected to turn red when the #Units handling is fixed.
  @Test public void topoDroidOwnHeaderIsPartialToday()
  {
    ImportWallsTask task = importSrv( "#Units Meters A=Degrees\n" + LEGS );
    assertTrue( "TopoDroid's own #Units line is not reported as partial any more: update this test", task.mPartial );
  }
}
