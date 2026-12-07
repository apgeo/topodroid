package com.topodroid.prefs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.preference.PreferenceManager;

import com.topodroid.TDX.TDInstance;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// Settings export followed by import of the same file must give back the same settings: the text size
// (scaled by the display density in memory, not in the saved setting), the beep length, a CRS name with
// spaces and a comma; and the export must write each setting once. Invented values.
@RunWith(RobolectricTestRunner.class)
public class TDSettingRoundTripTest
{
  private static final int ALL_GROUPS = 0x7fffffff;
  private static final String CRS = "Gauss-Boaga, fuso Ovest";

  private Context mCtx;
  private SharedPreferences mPrefs;

  @Before public void setUp()
  {
    mCtx = RuntimeEnvironment.getApplication();
    TDInstance.context = mCtx; // TDsafUri opens the uri through it
    mPrefs = PreferenceManager.getDefaultSharedPreferences( mCtx );
  }

  private static int count( List< String > lines, String key )
  {
    int n = 0;
    for ( String line : lines ) if ( line.matches( "[A-Z] " + key + "( .*)?" ) ) ++ n;
    return n;
  }

  /** export the settings, put other values in memory and in the preferences, import the file back
   * @return the exported lines
   */
  private List< String > roundTrip() throws IOException
  {
    mPrefs.edit()
      .putString( "DISTOX_TEXT_SIZE",   "20" )
      .putString( "DISTOX_BEEP_LENGTH", "300" )
      .putString( "DISTOX_CRS",         CRS )
      .commit();
    File file = new File( mCtx.getCacheDir(), "settings-esempio.txt" );
    Uri uri = Uri.fromFile( file );
    assertTrue( "export failed", TDSetting.exportSettings( mCtx, uri, mPrefs, ALL_GROUPS ) );
    List< String > lines = Files.readAllLines( file.toPath(), StandardCharsets.UTF_8 );

    TDSetting.mBeepLength = 150;
    TDSetting.mCRS        = "x";
    mPrefs.edit().putString( "DISTOX_TEXT_SIZE", "16" ).putString( "DISTOX_BEEP_LENGTH", "150" ).putString( "DISTOX_CRS", "x" ).commit();
    assertTrue( "import failed", TDSetting.importSettings( mCtx, uri, mPrefs, ALL_GROUPS ) );
    return lines;
  }

  @Test public void textSizeIsSavedAsSet() throws IOException
  {
    roundTrip();
    assertEquals( "saved text size", "20", mPrefs.getString( "DISTOX_TEXT_SIZE", null ) );
    int scaled = Math.max( TDSetting.getTextSize( 20 ), TDSetting.MIN_SIZE_TEXT );
    assertEquals( "text size in use", scaled, TDSetting.mTextSize );
  }

  @Test public void beepLengthComesBack() throws IOException
  {
    roundTrip();
    assertEquals( "beep length", 300, TDSetting.mBeepLength );
    assertEquals( "saved beep length", "300", mPrefs.getString( "DISTOX_BEEP_LENGTH", null ) );
  }

  @Test public void crsNameWithSpacesAndCommaComesBack() throws IOException
  {
    roundTrip();
    assertEquals( "CRS", CRS, TDSetting.mCRS );
    assertEquals( "saved CRS", CRS, mPrefs.getString( "DISTOX_CRS", null ) );
  }

  @Test public void exportWritesEachSettingOnce() throws IOException
  {
    List< String > lines = roundTrip();
    assertEquals( "Survex line end lines in the export", 1, count( lines, "DISTOX_SURVEX_EOL" ) );
    assertEquals( "Survex LRUD lines in the export",     1, count( lines, "DISTOX_SURVEX_LRUD" ) );
    assertEquals( "Compass export switch in the export", 1, count( lines, "EXPORT_DATA_COMPASS" ) );
  }
}
