package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import com.topodroid.inport.ParserShot;
import com.topodroid.util.TDFile;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.IllegalFormatException;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// A '%' typed in a splay comment or in the survey note must reach the VisualTopo (.tro, .trox) and
// cSurvey (.csx) exports as it is: the exporters must not use that text as a format string.
// Invented survey: two legs and one splay with a comment.
@RunWith(RobolectricTestRunner.class)
public class TDExporterPercentInTextTest
{
  private static final String SPLAY_COMMENT = "slope 30% wet";
  private static final String NOTE_LINE     = "50% flooded, 10%d dry";

  private DataHelper mData;
  private long mSid;
  private SurveyInfo mInfo;

  @Before public void setUp()
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx );
    mData = new DataHelper( ctx );
    assertTrue( "database not opened", mData.hasDB() );
    mSid = mData.setSurvey( "Pestera Inventata", SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "setSurvey returned " + mSid, mSid > 0 );
    ArrayList< ParserShot > shots = new ArrayList<>();
    shots.add( new ParserShot( "0", "1", 5.0f, 10.0f,  2.0f, 0.0f, 1, 0, false, false, false, "" ) );
    shots.add( new ParserShot( "1", "",  1.5f, 100.0f, 0.0f, 0.0f, 1, 0, false, false, false, SPLAY_COMMENT ) );
    shots.add( new ParserShot( "1", "2", 4.0f, 20.0f, -3.0f, 0.0f, 1, 0, false, false, false, "" ) );
    mData.insertImportShots( mSid, 1, shots );
    mData.updateSurveyDayAndComment( mSid, "2026.12.07", "" );
    mInfo = mData.selectSurveyInfo( mSid );
    assertTrue( "no survey info", mInfo != null );
  }

  @After public void tearDown() { if ( mData != null ) mData.closeDatabase(); }

  private interface Export { int run( BufferedWriter bw ); }

  private String export( String what, Export export )
  {
    StringWriter out = new StringWriter();
    try {
      int ret = export.run( new BufferedWriter( out ) );
      assertEquals( what + " export failed", 1, ret );
    } catch ( IllegalFormatException e ) {
      fail( what + " export threw " + e );
    }
    return out.toString();
  }

  @Test public void visualTopoTroKeepsPercentInSplayComment()
  {
    String tro = export( "tro", bw -> TDExporter.exportSurveyAsTro( bw, mSid, mData, mInfo, "pestera_inventata", null ) );
    assertTrue( "splay comment missing from .tro", tro.contains( SPLAY_COMMENT ) );
  }

  @Test public void visualTopoTroxKeepsPercentInSplayComment()
  {
    String trox = export( "trox", bw -> TDExporter.exportSurveyAsTrox( bw, mSid, mData, mInfo, "pestera_inventata", null ) );
    assertTrue( "splay comment missing from .trox", trox.contains( SPLAY_COMMENT ) );
  }

  @Test public void cSurveyKeepsPercentInSurveyNote() throws IOException
  {
    TDPath.setSurveyPaths( mInfo.name );
    File note = TDFile.getTopoDroidFile( TDPath.getSurveyNoteFile( mInfo.name ) );
    note.getParentFile().mkdirs();
    try ( FileWriter fw = new FileWriter( note ) ) {
      fw.write( NOTE_LINE + "\n" );
    }
    String csx = export( "csx", bw -> TDExporter.exportSurveyAsCsx( bw, mSid, mData, mInfo, null, null, null, "pestera_inventata" ) );
    assertTrue( "note line missing from .csx", csx.contains( NOTE_LINE ) );
  }
}
