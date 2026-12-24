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

  @Test public void goodManifestIsAccepted() throws IOException
  {
    ManifestInfo info = new ManifestInfo();
    int ret = Archiver.getOkManifest( null, zip( "pestera_inventata" ), info );
    assertTrue( "good manifest: name " + info.surveyName + " db " + info.dbVersion + " result " + ret, ret >= 0 );
  }

  @Test public void missingManifestIsRefused() throws IOException
  {
    assertTrue( Archiver.getOkManifest( null, zip( null, "1.jpg" ), new ManifestInfo() ) < 0 );
  }

  @Test public void existingSurveyIsRefused() throws IOException
  {
    data.names.add( "buca_dell_esempio" );
    assertTrue( Archiver.getOkManifest( null, zip( "buca_dell_esempio" ), new ManifestInfo() ) < 0 );
  }

  @Test public void photosUnpackedWhenManifestAccepted() throws IOException
  {
    String survey = "pestera_inventata";
    ManifestInfo info = new ManifestInfo();
    assertTrue( Archiver.getOkManifest( null, zip( survey ), info ) >= 0 );
    assertTrue( Archiver.unArchive( null, zip( survey, "1.jpg", "2.png" ), info ) >= 0 );
    assertTrue( photo( survey, "1.jpg" ).isFile() );
    assertTrue( photo( survey, "2.png" ).isFile() );
  }
}
