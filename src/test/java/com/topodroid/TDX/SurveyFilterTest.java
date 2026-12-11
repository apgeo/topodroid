package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

// The survey filter of the main window. Invented names.
public class SurveyFilterTest
{
  private static final List< String > NAMES = Arrays.asList( "Avenul_Inventat", "Pestera_Mare", "Sala_Mare" );

  @Test
  public void emptyFilterLetsAllThrough()
  {
    SurveyFilter f = new SurveyFilter();
    assertTrue( f.isEmpty() );
    assertEquals( NAMES, f.apply( NAMES ) );
    f.setText( "  " );
    assertTrue( f.isEmpty() );
    f.setText( null );
    assertTrue( f.isEmpty() );
    f.setText( "_ - ." ); // separators only
    assertTrue( f.isEmpty() );
  }

  @Test
  public void textFilter()
  {
    SurveyFilter f = new SurveyFilter();
    f.setText( " mare " );
    assertFalse( f.isEmpty() );
    assertEquals( "mare", f.getText() );
    assertEquals( Arrays.asList( "Pestera_Mare", "Sala_Mare" ), f.apply( NAMES ) );
    f.setText( "" );
    assertEquals( NAMES, f.apply( NAMES ) );
  }
}
