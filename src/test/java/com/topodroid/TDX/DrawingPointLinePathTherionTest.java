package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;

import com.topodroid.prefs.TDSetting;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Locale;

import org.junit.Test;

// Therion (th2) export of a sketch line drawn without control points: points closer than the
// "point spacing" (TDSetting.mBezierStep, 0.2 m by default) to the last written point are skipped,
// but the last point of the line must always be written, so the line keeps its end.
// Invented straight lines along X (scene units: 20 per metre).
public class DrawingPointLinePathTherionTest
{
  private static String therion( float... xs )
  {
    DrawingPointLinePath line = new DrawingPointLinePath( DrawingPath.DRAWING_PATH_LINE, true, false, 0 );
    line.addStartPoint( xs[0], 0 );
    for ( int k = 1; k < xs.length; ++k ) line.addPoint( xs[k], 0 );
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter( sw );
    line.toTherionPoints( pw, false );
    pw.flush();
    return sw.toString();
  }

  private static String lastLine( String s )
  {
    String[] lines = s.split( "\n" );
    return lines[ lines.length - 1 ].trim();
  }

  private static String point( float x ) { return String.format( Locale.US, "%.2f %.2f", x * TDSetting.mToTherion, -0.0f * TDSetting.mToTherion ); }

  @Test public void lastPointCloserThanTheSpacingIsWritten()
  {
    String th = therion( 0, 10, 20, 22 ); // last segment 2 units = 0.1 m < 0.2 m
    assertEquals( "line end in the th2:\n" + th, point( 22 ), lastLine( th ) );
  }

  @Test public void shortTwoPointLineKeepsBothPoints()
  {
    String th = therion( 0, 3 ); // 0.15 m line
    assertEquals( "points written:\n" + th, 2, th.trim().split( "\n" ).length );
  }
}
