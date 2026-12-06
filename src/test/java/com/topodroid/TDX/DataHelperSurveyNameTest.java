package com.topodroid.TDX;

import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.robolectric.RuntimeEnvironment;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

// DataHelper against a real (Robolectric) android.database.sqlite database, in the app's private
// files directory of the test application. Invented survey names only.
@RunWith(RobolectricTestRunner.class)
public class DataHelperSurveyNameTest
{
  private DataHelper mData;

  @Before public void setUp()
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx ); // TDPath reads the private dir from it when the class loads
    mData = new DataHelper( ctx );
    assertTrue( "database not opened", mData.hasDB() );
  }

  @After public void tearDown() { if ( mData != null ) mData.closeDatabase(); }

  @Test public void surveyNameWithApostropheIsFound()
  {
    String name = "Buca dell'Esempio";
    long sid = mData.setSurvey( name, SurveyInfo.DATAMODE_NORMAL );
    assertTrue( "setSurvey returned " + sid, sid > 0 );
    assertTrue( "exact case not found", mData.hasSurveyName( name ) );
    assertTrue( "lower case not found", mData.hasSurveyName( name.toLowerCase() ) );
    assertTrue( "upper case not found", mData.hasSurveyName( name.toUpperCase() ) );
  }
}
