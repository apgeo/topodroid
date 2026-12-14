package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

// Clearing a sketch manager (re-used by the x-section editor, the overview and the backup browser)
// must only drop the photo and audio points from the scrap: their DB records and files belong to
// the survey. Only the user deleting the point removes them (DrawingWindow.deletePoint -> destructor).
// A stub DataHelper stands in for the database; no survey data.
public class ScrapClearKeepsMediaTest
{
  // thrown by the stub after recording a delete, so the destructor never reaches the file system
  static final class Deleted extends RuntimeException
  {
    Deleted( String what ) { super( what ); }
  }

  static final class StubData extends DataHelper
  {
    final List< String > deleted = new ArrayList<>();

    StubData() { super( (Context)null ); }

    @Override synchronized boolean openSurveyDatabase( Context context ) { return false; }

    @Override void deletePhotoRecord( long sid, long id )
    {
      deleted.add( "photo " + id );
      throw new Deleted( "photo " + id );
    }

    @Override void deleteAudioRecord( long sid, long id )
    {
      deleted.add( "audio " + id );
      throw new Deleted( "audio " + id );
    }
  }

  private DataHelper mSavedData;
  private StubData mData;

  @Before public void setUp()
  {
    mSavedData = TopoDroidApp.mData;
    mData = new StubData();
    TopoDroidApp.mData = mData;
  }

  @After public void tearDown()
  {
    TopoDroidApp.mData = mSavedData;
  }

  @Test public void clearSketchItemsKeepsPhotoAndAudioRecords()
  {
    Scrap scrap = new Scrap( 0, "Pestera Inventata-1p" );
    scrap.addCommand( new DrawingPhotoPath( "entrance", 10, 20, 0, "", 7, 0 ) );
    scrap.addCommand( new DrawingAudioPath( 30, 40, 0, "", 8, 0 ) );
    assertEquals( 2, scrap.mCurrentStack.size() );

    try {
      scrap.clearSketchItems( false ); // a display reset (upstream 6.5.54 added the media flag; true is the TH2-edit clear)
    } catch ( Deleted e ) {
      fail( "clearing the sketch deleted the " + e.getMessage() + " record and file" );
    }
    assertTrue( "deleted: " + mData.deleted, mData.deleted.isEmpty() );
    assertEquals( 0, scrap.mCurrentStack.size() );
  }

  @Test public void deletingThePointStillDeletesItsRecord()
  {
    DrawingPhotoPath photo = new DrawingPhotoPath( "entrance", 10, 20, 0, "", 7, 0 );
    DrawingAudioPath audio = new DrawingAudioPath( 30, 40, 0, "", 8, 0 );
    try { photo.destructor(); fail( "photo destructor did not delete the record" ); } catch ( Deleted e ) { }
    try { audio.destructor(); fail( "audio destructor did not delete the record" ); } catch ( Deleted e ) { }
    assertEquals( "[photo 7, audio 8]", mData.deleted.toString() );
  }
}
