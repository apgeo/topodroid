package com.topodroid.TDX;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

// Station names whose trailing number has ten or more digits (beyond the int range, e.g. a date and a
// counter): the next name must be the number plus one, and the comparison of the station policies must
// order such names as numbers. Invented names.
public class DistoXStationNameLongNumberTest
{
  @Test public void incrementBeyondTheIntRange()
  {
    assertEquals( "A20261207002", DistoXStationName.incrementName( "A20261207001" ) );
    assertEquals( "20261207002",  DistoXStationName.incrementName( "20261207001" ) );
    assertEquals( "A2147483648",  DistoXStationName.incrementName( "A2147483647" ) );
    assertEquals( "leading zeros kept", "A00020261207002", DistoXStationName.incrementName( "A00020261207001" ) );
  }

  @Test public void compareBeyondTheIntRange()
  {
    assertTrue( "A20261207001 <= A20261207002", DistoXStationName.isLessOrEqual( "A20261207001", "A20261207002" ) );
    assertTrue( "not A20261207002 <= A20261207001", ! DistoXStationName.isLessOrEqual( "A20261207002", "A20261207001" ) );
    assertTrue( "20261207001 <= 20261207002", DistoXStationName.isLessOrEqual( "20261207001", "20261207002" ) );
    assertTrue( "not 20261207002 <= 20261207001", ! DistoXStationName.isLessOrEqual( "20261207002", "20261207001" ) );
    assertTrue( "A2147483647 <= A2147483648", DistoXStationName.isLessOrEqual( "A2147483647", "A2147483648" ) );
    assertTrue( "2147483647 <= 2147483648", DistoXStationName.isLessOrEqual( "2147483647", "2147483648" ) );
  }
}
