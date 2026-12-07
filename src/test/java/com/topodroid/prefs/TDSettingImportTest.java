package com.topodroid.prefs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.preference.PreferenceManager;

import com.topodroid.TDX.TDInstance;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

// Settings import must read the file the user picked (export writes there), and a line it
// cannot use must not crash the import task. Invented settings file.
@RunWith(RobolectricTestRunner.class)
public class TDSettingImportTest
{
  private static final int ALL_GROUPS = 0x7fffffff;

  private Context mCtx;
  private SharedPreferences mPrefs;

  @Before public void setUp()
  {
    mCtx = RuntimeEnvironment.getApplication();
    TDInstance.context = mCtx; // TDsafUri opens the uri through it
    mPrefs = PreferenceManager.getDefaultSharedPreferences( mCtx );
  }

  private Uri write( String name, String text ) throws IOException
  {
    File file = new File( mCtx.getCacheDir(), name );
    FileWriter fw = new FileWriter( file );
    fw.write( text );
    fw.close();
    return Uri.fromFile( file );
  }

  @Test public void importReadsThePickedFileAndSkipsBadLines() throws IOException
  {
    TDSetting.mExportZipSave     = false;
    TDSetting.mExportShotsFormat = -1;
    TDSetting.mDefaultTeam       = "Squadra Esempio";
    Uri uri = write( "settings-esempio.txt",
        "TopoDroid v. 6.5.53 650053 flag 65535\n"
      + "\n"                             // blank line
      + "S DISTOX_TEAM \n"               // empty string setting, as export writes it
      + "B DISTOX_ZIP_SAVE true\n"       // used to fall through into DISTOX_EXPORT_SHOTS
      + "I DISTOX_SIZE_BUTTONS abc\n"    // value that does not parse
      + "I DISTOX_EXPORT_SHOTS 2\n" );   // a good line after the bad one
    boolean ok = TDSetting.importSettings( mCtx, uri, mPrefs, ALL_GROUPS );
    assertTrue( "import of the picked file failed", ok );
    assertEquals( "team from the picked file", "", TDSetting.mDefaultTeam );
    assertTrue( "zip-save from the picked file", TDSetting.mExportZipSave );
    assertEquals( "export-shots after a bad line", 2, TDSetting.mExportShotsFormat );
  }

  @Test public void exportedSettingsImportBack() throws IOException
  {
    Uri uri = Uri.fromFile( new File( mCtx.getCacheDir(), "settings-roundtrip.txt" ) );
    assertTrue( "export failed", TDSetting.exportSettings( mCtx, uri, mPrefs, ALL_GROUPS ) );
    assertTrue( "import of the exported file failed", TDSetting.importSettings( mCtx, uri, mPrefs, ALL_GROUPS ) );
  }
}
