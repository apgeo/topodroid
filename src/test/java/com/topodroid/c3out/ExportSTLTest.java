package com.topodroid.c3out;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.topodroid.algo.cw.CWPoint;
import com.topodroid.math.Triangle3D;
import com.topodroid.math.Vector3D;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.StringWriter;
import java.util.ArrayList;

import org.junit.Test;

// STL export of 3D walls: the binary file must hold the 80-byte header, the facet count and
// 50 bytes per facet, with the count equal to the facets written; a wall face with more than three
// vertices (Powercrust) is written as triangles, in both the binary and the ASCII file.
// Invented geometry: two hull facets and one four-vertex face.
public class ExportSTLTest
{
  private static ExportSTL stl()
  {
    ExportSTL stl = new ExportSTL();
    stl.add( new CWPoint( 0, 0, 0 ), new CWPoint( 1, 0, 0 ), new CWPoint( 0, 1, 0 ) );
    stl.add( new CWPoint( 0, 0, 1 ), new CWPoint( 1, 0, 1 ), new CWPoint( 0, 1, 1 ) );
    Triangle3D quad = new Triangle3D( 4, 0 );
    quad.vertex[0] = new Vector3D( 0, 0, 2 );
    quad.vertex[1] = new Vector3D( 1, 0, 2 );
    quad.vertex[2] = new Vector3D( 1, 1, 2 );
    quad.vertex[3] = new Vector3D( 0, 1, 2 );
    quad.normal = new Vector3D( 0, 0, 1 );
    stl.mTriangles = new ArrayList<>();
    stl.mTriangles.add( quad );
    return stl;
  }

  @Test public void binaryStlIsCompleteAndCountsItsFacets()
  {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    assertTrue( "export failed", stl().exportBinary( new DataOutputStream( out ), false, true, false ) );
    byte[] b = out.toByteArray();
    assertEquals( "binary STL length (80 header + 4 count + 50 per facet, 4 facets)", 80 + 4 + 50 * 4, b.length );
    int count = ( b[80] & 0xff ) | ( ( b[81] & 0xff ) << 8 ) | ( ( b[82] & 0xff ) << 16 ) | ( ( b[83] & 0xff ) << 24 );
    assertEquals( "facet count in the header", 4, count );
  }

  @Test public void asciiStlFacetsAreTriangles() throws Exception
  {
    StringWriter sw = new StringWriter();
    assertTrue( "export failed", stl().exportASCII( new BufferedWriter( sw ), false, true, false ) );
    String[] lines = sw.toString().split( "\n" );
    int facets = 0;
    int vertices = -1;
    for ( String line : lines ) {
      String l = line.trim();
      if ( l.startsWith( "outer loop" ) ) { vertices = 0; ++ facets; }
      else if ( l.startsWith( "vertex" ) ) ++ vertices;
      else if ( l.startsWith( "endloop" ) ) assertEquals( "vertices in facet " + facets, 3, vertices );
    }
    assertEquals( "ASCII facets", 4, facets );
  }
}
