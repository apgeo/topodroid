package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import com.topodroid.util.TDFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.w3c.dom.Element;

// cSurvey export of sketch items: text typed by the user (labels, point text, options, audio and
// photo notes) must come out as well-formed XML that reads back as the same text, and the audio
// attachment must be well-formed. Invented sketch items, invented survey name.
@RunWith(RobolectricTestRunner.class)
public class CsurveyItemXmlTest
{
  private static final String SURVEY = "Pestera Inventata";
  private static final String TEXT    = "P1 & P2 <5m \"wet\" 'low'";
  private static final String OPTIONS = "-text \"a&b\"";

  private interface Item { void write( PrintWriter pw ); }

  // the first <item> element of the written XML; fails when the XML is not well-formed
  private static Element item( String what, Item item )
  {
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter( sw );
    item.write( pw );
    pw.flush();
    String xml = "<root>\n" + sw.toString() + "</root>\n";
    try {
      Element root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse( new ByteArrayInputStream( xml.getBytes( StandardCharsets.UTF_8 ) ) ).getDocumentElement();
      return (Element)root.getElementsByTagName( "item" ).item( 0 );
    } catch ( Exception e ) {
      fail( what + " is not well-formed XML: " + e.getMessage() + "\n" + xml );
      return null;
    }
  }

  @After public void tearDown() { BrushManager.mPointLib = null; }

  @Test public void labelTextAndOptionsAreEscaped()
  {
    DrawingLabelPath label = new DrawingLabelPath( TEXT, 10, 20, 0, OPTIONS, 0 );
    Element e = item( "label", pw -> label.toTCsurvey( pw, SURVEY, "PESTERA", "", null ) );
    assertEquals( "label text", TEXT, e.getAttribute( "text" ) );
    assertEquals( "label options", OPTIONS, e.getAttribute( "options" ) );
  }

  @Test public void pointTextAndOptionsAreEscaped()
  {
    DrawingPointPath point = new DrawingPointPath( 0, 10, 20, 0, TEXT, OPTIONS, 0 );
    Element e = item( "point", pw -> point.toTCsurvey( pw, SURVEY, "PESTERA", "", null ) );
    assertEquals( "point text", TEXT, e.getAttribute( "text" ) );
    assertEquals( "point options", OPTIONS, e.getAttribute( "options" ) );
  }

  @Test public void audioPointIsWellFormed() throws IOException
  {
    TDInstance.setContext( RuntimeEnvironment.getApplication() );
    assertNotNull( "no path base", TDPath.getPathBase() );
    long id = 7;
    File wav = TDFile.getMSfile( SURVEY + "/audio", id + ".wav" );
    wav.getParentFile().mkdirs();
    try ( FileOutputStream fos = new FileOutputStream( wav ) ) {
      fos.write( new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0 } );
    }
    DrawingAudioPath audio = new DrawingAudioPath( 10, 20, 0, null, id, 0 );
    // no text: the attachment alone must be well-formed
    Element e = item( "audio point", pw -> audio.toTCsurvey( pw, SURVEY, "PESTERA", "", null ) );
    Element att = (Element)e.getElementsByTagName( "attachment" ).item( 0 );
    assertEquals( "audio dataformat", "0", att.getAttribute( "dataformat" ) );
    assertTrue( "audio data", att.getAttribute( "data" ).length() > 0 );
  }

  @Test public void lineOptionsAreEscaped()
  {
    DrawingLinePath line = new DrawingLinePath( 0, 0, 0 );
    line.addStartPoint( 0, 0 );
    line.addPoint( 20, 0 );
    line.addPoint( 40, 10 );
    line.setOptions( OPTIONS );
    Element e = item( "line", pw -> line.toTCsurvey( pw, SURVEY, "PESTERA", "", null ) );
    assertEquals( "line options", OPTIONS, e.getAttribute( "options" ) );
  }

  @Test public void areaOptionsAreEscaped()
  {
    DrawingAreaPath area = new DrawingAreaPath( 0, 1, "a", true, 0 );
    area.addStartPoint( 0, 0 );
    area.addPoint( 20, 0 );
    area.addPoint( 20, 20 );
    area.setOptions( OPTIONS );
    Element e = item( "area", pw -> area.toTCsurvey( pw, SURVEY, "PESTERA", "", null ) );
    assertEquals( "area options", OPTIONS, e.getAttribute( "options" ) );
  }

  @Test public void xsectionNicknameIsEscaped()
  {
    TDInstance.setContext( RuntimeEnvironment.getApplication() );
    SymbolPointLibrary lib = new SymbolPointLibrary();
    lib.mPointSectionIndex = 0;
    BrushManager.mPointLib = lib;
    PlotInfo section = new PlotInfo();
    section.name  = "xx1";
    section.nick  = TEXT;
    section.start = "1";
    section.view  = "2";
    List< PlotInfo > all = new ArrayList<>();
    all.add( section );
    List< DrawingPath > paths = new ArrayList<>();
    paths.add( new DrawingPointPath( 0, 10, 20, 0, null, "-scrap pestera_inventata-xx1", 0 ) );
    Element e = item( "section point", pw -> DrawingIO.doExportAsTCsx( pw, SURVEY, "PESTERA", "", null, paths, all, new ArrayList< PlotInfo >() ) );
    assertEquals( "x-section nickname", TEXT, e.getAttribute( "sectiontext" ) );
  }
}
