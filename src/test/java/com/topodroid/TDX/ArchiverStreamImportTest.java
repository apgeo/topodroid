package com.topodroid.TDX;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

// Stream un-archiving of a survey ZIP (the normal ZIP import): the survey folder comes from the manifest
// of the same archive, never from an earlier one, and PNG photos are unpacked like JPG ones.
// Invented archives in a temporary folder; no survey.sql entry, so the database is not touched.
public class ArchiverStreamImportTest
{
  @Rule public TemporaryFolder tmp = new TemporaryFolder();

  /** survey table with only names */
  static class FakeData extends DataHelper
  {
    final Set< String > names = new HashSet<>();
    FakeData() { super( null ); }
    @Override public boolean hasSurveyName( String name ) { return names.contains( name ); }
  }

  private DataHelper savedData;
  private FakeData data;
  private File cwd;

  private static void setStatic( Class<?> cls, String name, Object value ) throws Exception
  {
    Field f = cls.getDeclaredField( name );
    f.setAccessible( true );
    f.set( null, value );
  }

  @Before public void setUp() throws Exception
  {
    savedData = TopoDroidApp.mData;
    data = new FakeData();
    TopoDroidApp.mData = data;
    cwd = tmp.newFolder( "TopoDroid" );
    setStatic( TDPath.class, "PATH_CW_DIR", cwd.getPath() );
    setStatic( TDPath.class, "ROOT_CW_DIR", cwd.getPath() );
    setStatic( Archiver.class, "mManifestSurveyname", null ); // as after the app start
  }

  @After public void tearDown() { TopoDroidApp.mData = savedData; }

  private static InputStream zip( String survey, String... entries ) throws IOException
  {
    ByteArrayOutputStream bout = new ByteArrayOutputStream();
    try ( ZipOutputStream zos = new ZipOutputStream( bout ) ) {
      if ( survey != null ) {
        zos.putNextEntry( new ZipEntry( "manifest" ) );
        zos.write( ( "6.5.53 653\n60\n" + survey + "\n2026.12.05\n" ).getBytes( StandardCharsets.UTF_8 ) );
        zos.closeEntry();
      }
      for ( String e : entries ) {
        zos.putNextEntry( new ZipEntry( e ) );
        zos.write( new byte[] { 1, 2, 3, 4 } );
        zos.closeEntry();
      }
    }
    return new ByteArrayInputStream( bout.toByteArray() );
  }

  private File photo( String survey, String name ) { return new File( cwd, survey + "/photo/" + name ); }

  @Test public void pngPhotosAreUnpackedLikeJpgPhotos() throws IOException
  {
    String survey = "pestera_inventata";
    assertTrue( Archiver.getOkManifest( null, zip( survey ) ) >= 0 );
    assertTrue( Archiver.unArchive( null, zip( survey, "1.jpg", "2.png" ) ) >= 0 );
    assertTrue( "jpg photo unpacked", photo( survey, "1.jpg" ).isFile() );
    assertTrue( "png photo must be unpacked into the survey photo folder", photo( survey, "2.png" ).isFile() );
  }

  @Test public void archiveWithoutCheckedManifestIsRefused() throws IOException
  {
    int ret = Archiver.unArchive( null, zip( null, "data.bin" ) );
    assertTrue( "un-archiving with no checked manifest must fail, got " + ret, ret < 0 );
  }

  @Test public void surveyNameIsNotReusedForTheNextArchive() throws IOException
  {
    String first = "pestera_inventata";
    assertTrue( Archiver.getOkManifest( null, zip( first ) ) >= 0 );
    assertTrue( Archiver.unArchive( null, zip( first, "1.jpg" ) ) >= 0 );
    // a second archive un-archived without its own manifest check
    int ret = Archiver.unArchive( null, zip( null, "6.jpg" ) );
    assertTrue( "un-archiving without a new manifest check must fail, got " + ret, ret < 0 );
    assertFalse( "a photo of another archive was written into " + first, photo( first, "6.jpg" ).exists() );
  }

  @Test public void refusedArchiveDoesNotLeaveTheExistingSurveyName() throws IOException
  {
    String existing = "buca_dell_esempio";
    data.names.add( existing );
    assertTrue( "archive of an existing survey is refused", Archiver.getOkManifest( null, zip( existing ) ) < 0 );
    int ret = Archiver.unArchive( null, zip( null, "5.jpg" ) );
    assertTrue( "un-archiving after a refused check must fail, got " + ret, ret < 0 );
    assertFalse( "a photo was written into the existing survey " + existing, photo( existing, "5.jpg" ).exists() );
  }
}
