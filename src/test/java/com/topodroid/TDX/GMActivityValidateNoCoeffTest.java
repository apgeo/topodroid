package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.topodroid.calib.CalibInfo;
import com.topodroid.dev.Device;

import java.lang.reflect.Field;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowToast;

// "Validate" compares the open calibration with another one of the same instrument. A calibration
// has coefficients only after a successful Compute; until then its coeff column is NULL.
// Validating with such a calibration on either side must say so, not crash.
// Invented instrument and data.
@RunWith(RobolectricTestRunner.class)
public class GMActivityValidateNoCoeffTest
{
  private static final String ADDRESS = "00:11:22:33:44:55";

  private DeviceHelper mDData;
  private GMActivity mActivity;

  @Before public void setUp() throws Exception
  {
    Context ctx = RuntimeEnvironment.getApplication();
    TDInstance.setContext( ctx );
    mDData = new DeviceHelper( ctx );
    TDInstance.setDeviceA( new Device( ADDRESS, "DistoX-0000", "DistoX-0000", "esempio" ) );
    mActivity = new GMActivity();
    Field f = GMActivity.class.getDeclaredField( "mApp_mDData" );
    f.setAccessible( true );
    f.set( mActivity, mDData );
  }

  @After public void tearDown() { if ( mDData != null ) mDData.closeDatabase(); }

  private long calibWithData( String name )
  {
    long cid = mDData.insertCalibInfo( name, "2026.12.07", ADDRESS, "", CalibInfo.ALGO_LINEAR, 1 );
    assertTrue( "insertCalibInfo " + name + " returned " + cid, cid > 0 );
    for ( int k = 0; k < 16; ++k ) { // validate needs at least 16 data on each side
      mDData.insertGM( cid, 16000 + 100*k, 200 - 30*k, -500 + 50*k, 9000 - 70*k, 3000 + 40*k, 2000 - 20*k, 0L );
    }
    return cid;
  }

  private void assertNoCoeffMessage()
  {
    String expected = RuntimeEnvironment.getApplication().getString( R.string.calib_no_coeff );
    assertEquals( "validate message", expected, ShadowToast.getTextOfLatestToast() );
  }

  @Test public void validateAgainstUncomputedCalibration()
  {
    TDInstance.cid = calibWithData( "calib-esempio-a" );
    calibWithData( "calib-esempio-b" );
    mActivity.validateCalibration( "calib-esempio-b" ); // no coefficients on either side
    assertNoCoeffMessage();
  }

  @Test public void validateWhenOnlyTheOpenCalibrationIsUncomputed()
  {
    TDInstance.cid = calibWithData( "calib-esempio-c" );
    long other = calibWithData( "calib-esempio-d" );
    byte[] coeff = new byte[ 52 ]; // all zero, with the default non-linear bytes
    coeff[48] = coeff[49] = coeff[50] = coeff[51] = (byte)0xff;
    mDData.updateCalibCoeff( other, com.topodroid.calib.CalibAlgo.coeffToString( coeff, null ) );
    mActivity.validateCalibration( "calib-esempio-d" );
    assertNoCoeffMessage();
  }
}
