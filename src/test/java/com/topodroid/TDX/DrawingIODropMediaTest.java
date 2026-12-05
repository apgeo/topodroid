package com.topodroid.TDX;

import com.topodroid.util.TDVersion;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

// Deleting a photo from the photo list rewrites the sketch .tdr without that photo point
// (DrawingIO.changeTdrFileDropMedia). Every other photo and audio point must stay in the file.
// Invented sketch with only media points; no survey data.
public class DrawingIODropMediaTest
{
  @Rule public TemporaryFolder tmp = new TemporaryFolder();

  private File writeTdr( DrawingPath... items ) throws IOException
  {
    File file = new File( tmp.getRoot(), "Buca dell'Esempio-1p.tdr" );
    try ( DataOutputStream dos = new DataOutputStream( new FileOutputStream( file ) ) ) {
      dos.write( 'V' );
      dos.writeInt( TDVersion.VERSION_TDR );
      for ( DrawingPath item : items ) item.toDataStream( dos, -1 );
      dos.write( 'E' );
    }
    return file;
  }

  // media points left in the file, in order
  private List< String > readMedia( File file ) throws IOException
  {
    List< String > ret = new ArrayList<>();
    try ( DataInputStream dis = new DataInputStream( new FileInputStream( file ) ) ) {
      assertEquals( 'V', dis.read() );
      int version = dis.readInt();
      for ( int what = dis.read(); what != 'E'; what = dis.read() ) {
        if ( what == 'Y' ) {
          ret.add( "photo " + DrawingPhotoPath.loadDataStream( version, dis, 0, 0 ).mId );
        } else if ( what == 'Z' ) {
          ret.add( "audio " + DrawingAudioPath.loadDataStream( version, dis, 0, 0 ).mId );
        } else {
          throw new IOException( "unexpected record " + what );
        }
      }
    }
    return ret;
  }

  private static DrawingPhotoPath photo( long id ) { return new DrawingPhotoPath( "", 10, 20, 0, "", id, 0 ); }
  private static DrawingAudioPath audio( long id ) { return new DrawingAudioPath( 30, 40, 0, "", id, 0 ); }

  @Test public void droppingAPhotoKeepsTheAudioPointsBeforeIt() throws IOException
  {
    File tdr = writeTdr( audio( 8 ), photo( 7 ), photo( 9 ), audio( 10 ) );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertEquals( "[audio 8, photo 9, audio 10]", readMedia( tdr ).toString() );
  }

  @Test public void droppingAnAudioKeepsThePhotoPointsBeforeIt() throws IOException
  {
    File tdr = writeTdr( photo( 7 ), audio( 8 ), audio( 10 ) );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_AUDIO, 8 ) );
    assertEquals( "[photo 7, audio 10]", readMedia( tdr ).toString() );
  }

  @Test public void droppingAPhotoThatIsNotInTheSketchKeepsEverything() throws IOException
  {
    File tdr = writeTdr( audio( 8 ), photo( 9 ), audio( 10 ) );
    byte[] before = Files.readAllBytes( tdr.toPath() );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertEquals( "[audio 8, photo 9, audio 10]", readMedia( tdr ).toString() );
    assertArrayEquals( "file changed", before, Files.readAllBytes( tdr.toPath() ) );
  }

  // an area record with two border points: the sketch loader reads it and drops it (fewer than 3 points)
  private static void writeTwoPointArea( DataOutputStream dos ) throws IOException
  {
    dos.write( 'A' );
    dos.writeUTF( "water" ); dos.writeUTF( "" ); dos.writeUTF( "" ); // name, group, prefix
    dos.writeInt( 1 ); dos.write( 1 ); dos.writeFloat( 0 );           // count, visible, orientation
    dos.writeInt( 0 ); dos.writeInt( 0 ); dos.writeInt( 0 );          // level, scrap, scale
    dos.writeUTF( "" );                                               // options
    dos.writeInt( 2 );
    dos.writeFloat( 1 ); dos.writeFloat( 2 ); dos.write( 0 );
    dos.writeFloat( 3 ); dos.writeFloat( 4 ); dos.write( 0 );
  }

  @Test public void anUnreadableItemDoesNotStopTheRewrite() throws IOException
  {
    File tdr = new File( tmp.getRoot(), "Buca dell'Esempio-2p.tdr" );
    try ( DataOutputStream dos = new DataOutputStream( new FileOutputStream( tdr ) ) ) {
      dos.write( 'V' );
      dos.writeInt( TDVersion.VERSION_TDR );
      audio( 8 ).toDataStream( dos, -1 );
      writeTwoPointArea( dos );
      photo( 7 ).toDataStream( dos, -1 );
      dos.write( 'E' );
    }
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertEquals( "[audio 8]", readMedia( tdr ).toString() );
    assertFalse( "temporary file left behind", new File( tdr.getPath() + "_x" ).exists() );
  }

  // a sketch with a tail after the items: 'F', then other records, then 'E'
  @Test public void theEndOfItemsMarkerIsKeptAsItWas() throws IOException
  {
    File tdr = new File( tmp.getRoot(), "Buca dell'Esempio-3p.tdr" );
    try ( DataOutputStream dos = new DataOutputStream( new FileOutputStream( tdr ) ) ) {
      dos.write( 'V' );
      dos.writeInt( TDVersion.VERSION_TDR );
      audio( 8 ).toDataStream( dos, -1 );
      dos.write( 'F' );
      dos.write( new byte[] { 1, 2, 3, 4, 5 } ); // invented tail bytes, copied as they are
      dos.write( 'E' );
    }
    byte[] before = Files.readAllBytes( tdr.toPath() );
    assertTrue( DrawingIO.changeTdrFileDropMedia( tdr.getPath(), MediaInfo.MEDIA_PHOTO, 7 ) );
    assertArrayEquals( "file changed", before, Files.readAllBytes( tdr.toPath() ) );
  }
}
