package com.topodroid.TDX;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

// ShotNewDialog.onCreate looks up its three buttons by id and sets their click listener with no
// null check, so every layout variant of shot_new_dialog must carry the same ids.
@RunWith(RobolectricTestRunner.class)
public class ShotNewDialogLayoutTest
{
  private static void checkButtons( String orientation )
  {
    Context ctx = RuntimeEnvironment.getApplication();
    View v = LayoutInflater.from( ctx ).inflate( R.layout.shot_new_dialog, null );
    assertNotNull( orientation + " layout has no button_ok_shot_name",   v.findViewById( R.id.button_ok_shot_name ) );
    assertNotNull( orientation + " layout has no button_save_shot_name", v.findViewById( R.id.button_save_shot_name ) );
    assertNotNull( orientation + " layout has no button_cancel",         v.findViewById( R.id.button_cancel ) );
  }

  @Test @Config(qualifiers = "port")
  public void portraitLayoutHasTheDialogButtons() { checkButtons( "portrait" ); }

  @Test @Config(qualifiers = "land")
  public void landscapeLayoutHasTheDialogButtons() { checkButtons( "landscape" ); }
}
