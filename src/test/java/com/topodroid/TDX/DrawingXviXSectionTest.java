package com.topodroid.TDX;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.RectF;

import com.topodroid.types.PlotType;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// The XVI export draws each x-section sketch from its .tdr file. A .tdr written by the current
// writer has a scrap-index record ('N') after the header; the XVI reader must step over it and draw
// the items that follow. Invented survey and x-section with a single label.
@RunWith(RobolectricTestRunner.class)
public class DrawingXviXSectionTest
{
  @Test public void xsectionItemsReachTheXvi() throws Exception
  {
    TDInstance.setContext( RuntimeEnvironment.getApplication() );
    TDPath.setSurveyPaths( "Pestera Inventata" );
    String scrapfile = "Pestera Inventata-xx1.tdr";
    File tdr = new File( TDPath.getTdrFile( scrapfile ) );
    tdr.getParentFile().mkdirs();

    List< DrawingPath > paths = new ArrayList<>();
    paths.add( new DrawingLabelPath( "P1", 10, 20, 0, null, 0 ) );
    try ( DataOutputStream dos = new DataOutputStream( new FileOutputStream( tdr ) ) ) {
      DrawingIO.exportDataStream( (int)PlotType.PLOT_X_SECTION, dos, null, "Pestera Inventata-xx1", 0, 0, new RectF( 0, 0, 100, 100 ), paths, 0 );
    }
    assertTrue( "tdr not written", tdr.length() > 0 );

    Method tdrToXvi = DrawingXvi.class.getDeclaredMethod( "tdrToXvi", PrintWriter.class, String.class, float.class, float.class, float.class, float.class );
    tdrToXvi.setAccessible( true );
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter( sw );
    tdrToXvi.invoke( null, pw, scrapfile, 0f, 0f, 0f, 0f );
    pw.flush();
    assertTrue( "x-section items missing from the XVI sketch", sw.toString().contains( "{ " ) );
  }
}
