package com.topodroid.TDX;

import com.topodroid.types.PlotType;
import com.topodroid.util.TDFile;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

// The sketch save (SavePlotFileTask) writes a temp file, moves the tdr file to .bck and renames the temp file
// to the tdr file. When the write fails the tdr file and its backup must stay as they are, and the task must
// report the failure. Invented sketch with only audio points; no survey data.
public class SavePlotFileTaskFailedWriteTest
{
  // the temp folder of the app (here ./TDX/tmp: android.os.Environment gives no base folder in a JVM test);
  // the tdr folder of the test is made beside it, because a temp file can be renamed only inside one filesystem
  private static final File TEMP_DIR = TDFile.getExternalTempFile( "x" ).getParentFile(); // this creates the folder

  @Rule public TemporaryFolder tmp = new TemporaryFolder( TEMP_DIR.getAbsoluteFile().getParentFile() );

  private static final String FULLNAME = "pestera_inventata-1p";
  private static final byte[] OLD_SKETCH = "the sketch as saved before".getBytes( StandardCharsets.US_ASCII );
  private static final byte[] OLD_BACKUP = "the backup of the sketch".getBytes( StandardCharsets.US_ASCII );

  private Object savedTdrRoot;
  private File tdrDir;
  private File tempDir;
  private File tdr;
  private File bck;

  private static Field tdrRoot() throws Exception
  {
    Field f = TDPath.class.getDeclaredField( "APP_TDR_ROOT" );
    f.setAccessible( true );
    return f;
  }

  @Before public void setUp() throws Exception
  {
    savedTdrRoot = tdrRoot().get( null );
    tdrDir = tmp.newFolder( "tdr" );
    tdrRoot().set( null, tdrDir.getPath() );
    tdr = new File( TDPath.getTdrFileWithExt( FULLNAME ) );
    bck = new File( tdr.getPath() + TDPath.BCK_SUFFIX );
    assertEquals( "tdr folder of the test", tdrDir, tdr.getParentFile() );
    Files.write( tdr.toPath(), OLD_SKETCH );
    Files.write( bck.toPath(), OLD_BACKUP );
    tempDir = TEMP_DIR;
    clearTempDir();
  }

  @After public void tearDown() throws Exception
  {
    tdrDir.setWritable( true );
    tempDir.setWritable( true );
    clearTempDir();
    tdrRoot().set( null, savedTdrRoot );
  }

  private void clearTempDir()
  {
    File[] files = tempDir.listFiles();
    if ( files != null ) for ( File f : files ) f.delete();
  }

  private int tempFiles()
  {
    String[] names = tempDir.list();
    return ( names == null )? 0 : names.length;
  }

  private static DrawingAudioPath audio( long id ) { return new DrawingAudioPath( 30, 40, 0, "", id, 0 ); }

  /** a drawing item that takes the file away from under the save: from here on every write to the file
   *  fails with an IOException, as it does when the storage becomes full
   */
  private static DrawingPath fileFailsFromHere()
  {
    return new DrawingPath( DrawingPath.DRAWING_PATH_POINT, null, 0 ) {
      @Override void toDataStream( DataOutputStream dos, int scrap )
      {
        try { dos.close(); } catch ( IOException e ) { /* as the drawing items do */ }
      }
    };
  }

  /** @return invented sketch items: audio points (33 bytes each in the tdr file)
   * @param n   number of points
   */
  private static List< DrawingPath > audioPoints( int n )
  {
    List< DrawingPath > paths = new ArrayList<>();
    for ( int k = 1; k <= n; ++k ) paths.add( audio( k ) );
    return paths;
  }

  private boolean save( List< DrawingPath > paths )
  {
    final Resources res = new Resources( null, null, null );
    Context context = new ContextWrapper( null ) {
      @Override public Resources getResources() { return res; }
    };
    PlotInfo info = new PlotInfo();
    // the task that saves a list of items (used when a sketch is split); it shares the write and rename with the sketch save
    SavePlotFileTask task = new SavePlotFileTask( context, null, null, null, null, paths, info, FULLNAME, PlotType.PLOT_PLAN, 0, 0 );
    return task.doInBackground();
  }

  private void assertSketchAndBackupUntouched() throws IOException
  {
    assertArrayEquals( "the sketch file was replaced although the save failed", OLD_SKETCH, Files.readAllBytes( tdr.toPath() ) );
    assertArrayEquals( "the backup was replaced although the save failed", OLD_BACKUP, Files.readAllBytes( bck.toPath() ) );
  }

  @Test public void aGoodSaveReplacesTheSketchAndKeepsTheOldOneAsBackup() throws IOException
  {
    assertTrue( "the save must report success", save( audioPoints( 1000 ) ) );
    byte[] saved = Files.readAllBytes( tdr.toPath() );
    assertTrue( "the sketch file must hold the 1000 audio points", saved.length > 33000 );
    assertEquals( "the sketch file must start with the version record", 'V', saved[0] );
    assertEquals( "the sketch file must end with the end record", 'E', saved[ saved.length - 1 ] );
    assertArrayEquals( "the previous sketch must be the backup", OLD_SKETCH, Files.readAllBytes( bck.toPath() ) );
    assertEquals( "temp files left", 0, tempFiles() );
  }

  @Test public void aSaveWhoseWritesFailLeavesTheSketchAndItsBackup() throws IOException
  {
    List< DrawingPath > paths = audioPoints( 1000 ); // 33 kB: several times the 8 kB write buffer
    paths.add( 1, fileFailsFromHere() );             // the file fails after the first point
    boolean saved = save( paths );
    assertSketchAndBackupUntouched();
    assertFalse( "the save must report the failure", saved );
    assertEquals( "the incomplete temp file must be deleted", 0, tempFiles() );
  }

  @Test public void aSaveThatCannotCreateItsTempFileLeavesTheSketchAndItsBackup() throws IOException
  {
    assertTrue( tempDir.setWritable( false ) );
    assumeFalse( "cannot make the temp folder read-only (running as root?)", tempDir.canWrite() );
    boolean saved = save( audioPoints( 10 ) );
    assertSketchAndBackupUntouched();
    assertFalse( "the save must report the failure", saved );
  }

  @Test public void aSaveWhoseTempFileCannotBeRenamedReportsTheFailure() throws IOException
  {
    assertTrue( tdrDir.setWritable( false ) ); // nothing can be renamed or deleted in the tdr folder
    assumeFalse( "cannot make the tdr folder read-only (running as root?)", tdrDir.canWrite() );
    boolean saved = save( audioPoints( 10 ) );
    assertSketchAndBackupUntouched();
    assertFalse( "the save must report that the sketch file is not the new one", saved );
  }

  @Test public void renamingATempFileThatDoesNotExistFails() throws IOException
  {
    assertFalse( "renaming a missing temp file must not report success",
                 TDFile.renameExternalTempFile( "no-such-temp-file", tdr.getPath() ) );
    assertArrayEquals( "sketch file", OLD_SKETCH, Files.readAllBytes( tdr.toPath() ) );
  }
}
