package com.topodroid.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

// Tolerant matching used to filter the survey list of the main window.
// All names are invented.
public class TDTextMatchTest
{
  private static final List< String > NAMES = Arrays.asList(
    "Avenul_Inventat", "Ghetarul_de_Proba", "Pestera_Mare", "Peștera_Mică", "Pestera_Ursilor_Fictiva",
    "Sala_Mare", "Mareni_2", "PM-2026", "Izbuc.Test", "avenul-mic"
  );

  private static List< String > filter( String query ) { return TDTextMatch.filter( NAMES, query ); }

  @Test
  public void emptyQueryKeepsEverythingInOrder()
  {
    assertEquals( NAMES, filter( "" ) );
    assertEquals( NAMES, filter( "   " ) );
    assertEquals( NAMES, filter( null ) );
  }

  @Test
  public void caseAccentsAndSeparatorsAreIgnored()
  {
    assertEquals( Arrays.asList( "Peștera_Mică" ), filter( "PESTERA MICA" ) );
    assertEquals( Arrays.asList( "Peștera_Mică" ), filter( "peștera-mică" ) );
    assertEquals( Arrays.asList( "Izbuc.Test" ), filter( "izbuc test" ) );
    assertEquals( Arrays.asList( "Avenul_Inventat", "avenul-mic" ), filter( "AVENUL" ) );
  }

  @Test
  public void everyWordMustMatchInAnyOrder()
  {
    assertEquals( Arrays.asList( "Pestera_Mare" ), filter( "mare pestera" ) );
    assertEquals( Arrays.asList( "Pestera_Ursilor_Fictiva" ), filter( "fict urs" ) );
    assertTrue( filter( "pestera nonexistent" ).isEmpty() );
  }

  @Test
  public void betterMatchesComeFirst()
  {
    // "Mareni_2" starts with "mare"; "Pestera_Mare", "Sala_Mare" have a word starting with it
    assertEquals( Arrays.asList( "Mareni_2", "Pestera_Mare", "Sala_Mare" ), filter( "mare" ) );
    // whole name before prefix
    assertEquals( "Sala_Mare", filter( "sala mare" ).get( 0 ) );
  }

  @Test
  public void typingErrorsInLongerWords()
  {
    assertEquals( Arrays.asList( "Ghetarul_de_Proba" ), filter( "ghetrul" ) );   // missing letter
    assertEquals( Arrays.asList( "Ghetarul_de_Proba" ), filter( "gheatrul" ) );  // swapped letters
    assertEquals( Arrays.asList( "Ghetarul_de_Proba" ), filter( "ghetxrul" ) );  // wrong letter
    assertEquals( Arrays.asList( "Pestera_Ursilor_Fictiva" ), filter( "ursiolr" ) );
    assertEquals( Arrays.asList( "Avenul_Inventat" ), filter( "inevntat" ) );
    // exact matches rank before approximate ones
    List< String > res = filter( "pestera" );
    assertEquals( Arrays.asList( "Pestera_Mare", "Peștera_Mică", "Pestera_Ursilor_Fictiva" ), res );
  }

  @Test
  public void shortWordsAreNotFuzzy()
  {
    assertTrue( filter( "xyz" ).isEmpty() );
    assertTrue( filter( "mra" ).isEmpty() );
    assertEquals( Arrays.asList( "PM-2026" ), filter( "2026" ) );
  }

  @Test
  public void approximateDistance()
  {
    assertEquals( 0, TDTextMatch.approxDistance( "mare", "pestera mare", 2 ) );
    assertEquals( 1, TDTextMatch.approxDistance( "mrae", "pestera mare", 2 ) );
    assertEquals( 1, TDTextMatch.approxDistance( "maare", "pestera mare", 2 ) );
    assertEquals( 2, TDTextMatch.approxDistance( "abcdef", "xyz", 1 ) ); // capped at max+1
    assertEquals( TDTextMatch.NO_MATCH, TDTextMatch.score( "zzzzzzzz", "pestera mare" ) );
  }
}
