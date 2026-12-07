package com.topodroid.TDX;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Method;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// Deleting a survey deletes its folder <work folder>/<survey name>. A survey named ".", "..", "zip",
// "tmp", ... has no folder of its own: the delete must not remove the work folder (all surveys and the
// database), its parent, or the ZIP backups. Such names are refused when a survey is created or renamed.
// Invented names and files.
@RunWith(RobolectricTestRunner.class)
public class TDPathDeleteSurveyDirTest
{
  private DataHelper mData;
  private File mCwd;

  @Before public void setUp()
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx ); // TDPath reads the private dir from it when the class loads
    mData = new DataHelper( ctx ); // creates the database in the work folder
    assertTrue( "database not opened", mData.hasDB() );
    mCwd = new File( TDPath.getPathBase() );
    // the ".." case deletes the parent of the work folder on an unfixed tree: it must be a test temp folder
    try {
      String tmp = new File( System.getProperty( "java.io.tmpdir" ) ).getCanonicalPath();
      assertTrue( "work folder outside the temp dir: " + mCwd, mCwd.getParentFile().getCanonicalPath().startsWith( tmp + File.separator ) );
    } catch ( IOException e ) {
      throw new AssertionError( e );
    }
  }

  @After public void tearDown() { if ( mData != null ) mData.closeDatabase(); }

  private static File touch( File dir, String name ) throws IOException
  {
    dir.mkdirs();
    File file = new File( dir, name );
    try ( FileWriter fw = new FileWriter( file ) ) { fw.write( "invented" ); }
    return file;
  }

  @Test public void ordinarySurveyFolderIsDeleted() throws IOException
  {
    File photo = touch( new File( mCwd, "Pestera Inventata/photo" ), "1.jpg" );
    TDPath.deleteSurveyDir( "Pestera Inventata" );
    assertFalse( "photo of the deleted survey", photo.exists() );
    assertFalse( "folder of the deleted survey", new File( mCwd, "Pestera Inventata" ).exists() );
  }

  @Test public void surveyNamedZipKeepsZipBackups() throws IOException
  {
    File zip = touch( new File( mCwd, "zip" ), "Buca dell'Esempio.zip" );
    TDPath.deleteSurveyDir( "zip" );
    assertTrue( "ZIP backup of another survey deleted", zip.exists() );
  }

  @Test public void surveyNamedDotKeepsWorkFolder() throws IOException
  {
    File other = touch( new File( mCwd, "Buca dell'Esempio/tdr" ), "Buca dell'Esempio-1p.tdr" );
    File db = new File( TDPath.getDatabase() );
    assertTrue( "database file", db.exists() );
    TDPath.deleteSurveyDir( "." );
    assertTrue( "sketch of another survey deleted", other.exists() );
    assertTrue( "database deleted", db.exists() );
  }

  @Test public void surveyNamedDotDotKeepsParentFolder() throws IOException
  {
    File other = touch( new File( mCwd.getParentFile(), "AltraCartella" ), "nota.txt" );
    File db = new File( TDPath.getDatabase() );
    TDPath.deleteSurveyDir( ".." );
    assertTrue( "file next to the work folder deleted", other.exists() );
    assertTrue( "database deleted", db.exists() );
  }

  @Test public void surveyNamedAsDatabaseKeepsDatabase()
  {
    File db = new File( TDPath.getDatabase() );
    TDPath.deleteSurveyDir( db.getName() );
    assertTrue( "database deleted", db.exists() );
  }

  // TDPath.isReservedSurveyName (called by the new-survey and rename dialogs) through reflection,
  // so that this class compiles also without it
  @Test public void reservedNamesAreRefused() throws Exception
  {
    Method m = TDPath.class.getDeclaredMethod( "isReservedSurveyName", String.class );
    m.setAccessible( true );
    String[] reserved = { ".", "..", "zip", "ZIP", "tmp", "thconfig", "c3export" };
    for ( String name : reserved ) assertTrue( "name " + name + " accepted", (Boolean)m.invoke( null, name ) );
    String[] ok = { "Pestera Inventata", "zipper", "tmp2", "...", ".grotta", "Buca dell'Esempio" };
    for ( String name : ok ) assertFalse( "name " + name + " refused", (Boolean)m.invoke( null, name ) );
  }
}
