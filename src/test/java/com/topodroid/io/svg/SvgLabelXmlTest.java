package com.topodroid.io.svg;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import com.topodroid.TDX.DrawingLabelPath;

import java.io.ByteArrayInputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.w3c.dom.Element;

// SVG export of a sketch label: the label text must be escaped so that the SVG stays well-formed
// XML and reads back as the text the caver typed. Invented label.
@RunWith(RobolectricTestRunner.class)
public class SvgLabelXmlTest
{
  @Test public void labelTextIsEscaped()
  {
    String text = "P1 & P2 <5m";
    DrawingLabelPath label = new DrawingLabelPath( text, 10, 20, 0, null, 0 );
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter( sw );
    DrawingSvgBase.writeLabel( pw, label, 0, 0 );
    pw.flush();
    String xml = "<svg>\n" + sw.toString() + "</svg>\n";
    try {
      Element root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse( new ByteArrayInputStream( xml.getBytes( StandardCharsets.UTF_8 ) ) ).getDocumentElement();
      Element t = (Element)root.getElementsByTagName( "text" ).item( 0 );
      assertEquals( "label text", text, t.getTextContent() );
    } catch ( org.xml.sax.SAXException | java.io.IOException | javax.xml.parsers.ParserConfigurationException e ) {
      fail( "SVG label is not well-formed XML: " + e.getMessage() + "\n" + xml );
    }
  }

  @Test public void stationNameIsEscaped() throws Exception
  {
    String name = "A&B<1";
    java.lang.reflect.Method m = DrawingSvgBase.class.getDeclaredMethod( "toSvgName", PrintWriter.class, String.class, String.class, float.class, float.class );
    m.setAccessible( true );
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter( sw );
    m.invoke( null, pw, name, "black", 10f, 20f );
    pw.flush();
    String xml = sw.toString();
    try {
      Element g = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse( new ByteArrayInputStream( xml.getBytes( StandardCharsets.UTF_8 ) ) ).getDocumentElement();
      assertEquals( "group id", "station-" + name, g.getAttribute( "id" ) );
      Element t = (Element)g.getElementsByTagName( "text" ).item( 0 );
      assertEquals( "station text", name, t.getTextContent() );
    } catch ( org.xml.sax.SAXException e ) {
      fail( "SVG station name is not well-formed XML: " + e.getMessage() + "\n" + xml );
    }
  }
}
