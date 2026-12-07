package com.topodroid.TDX;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.topodroid.types.PlotType;

import java.io.BufferedWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// Therion (th2) export from the overview window: a section point whose x-section has no .tdr file
// (a photo x-section, or a sketch that was never saved) must not stop the export.
// Invented survey with one plan scrap holding one section point.
@RunWith(RobolectricTestRunner.class)
public class DrawingIOOverviewTherionTest
{
  private static final int SECTION = 0; // index of the section point in the test library

  @After public void tearDown() { BrushManager.mPointLib = null; }

  @Test public void missingXSectionFileDoesNotStopTheExport()
  {
    TDInstance.setContext( RuntimeEnvironment.getApplication() );
    TDPath.setSurveyPaths( "pestera_inventata" );
    SymbolPointLibrary lib = new SymbolPointLibrary();
    lib.mPointSectionIndex = SECTION;
    BrushManager.mPointLib = lib;

    DrawingPointPath section = new DrawingPointPath( SECTION, 100, 100, 0, null, "-scrap pestera_inventata-xx9", 0 );
    section.mPlotName = "pestera_inventata-1p";
    assertTrue( "not a section point", BrushManager.isPointSection( section.mPointType ) );
    Scrap scrap = new Scrap( 0, "pestera_inventata-1p" );
    scrap.mCurrentStack.add( section );
    List< Scrap > scraps = new ArrayList<>();
    scraps.add( scrap );

    StringWriter sw = new StringWriter();
    BufferedWriter out = new BufferedWriter( sw );
    try {
      DrawingIO.exportTherionMultiPlots( (int)PlotType.PLOT_PLAN, out, "pestera_inventata-1p", null, 0, 0,
        scraps, new ArrayList< DrawingStationName >(), new ArrayList< DrawingSplayPath >() );
      out.flush();
    } catch ( NullPointerException e ) {
      fail( "overview th2 export threw " + e );
    } catch ( java.io.IOException e ) {
      fail( "overview th2 export: " + e );
    }
    assertTrue( "scrap missing from the th2:\n" + sw, sw.toString().contains( "endscrap" ) );
  }
}
