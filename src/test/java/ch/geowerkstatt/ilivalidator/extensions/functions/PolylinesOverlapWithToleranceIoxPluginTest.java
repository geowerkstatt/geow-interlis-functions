package ch.geowerkstatt.ilivalidator.extensions.functions;

import ch.ehi.basics.logging.EhiLogger;
import ch.interlis.ili2c.Ili2cFailure;
import ch.interlis.iox.IoxException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

/**
 * Each case is a pair of lines filtered by its own set constraint, with a tolerance of 5 mm.
 * A constraint error means the function reported an overlap.
 */
public final class PolylinesOverlapWithToleranceIoxPluginTest {
    private static final String TEST_DATA = "PolylinesOverlapWithTolerance/TestData.xtf";
    private static final String TEST_MODEL = "PolylinesOverlapWithTolerance/PolylinesOverlapWithTolerance.ili";
    private ValidationTestHelper vh = null;

    @BeforeAll
    static void init() {
        EhiLogger.getInstance().setTraceFilter(false);
    }

    @BeforeEach
    void setUp() throws Ili2cFailure, IoxException {
        vh = new ValidationTestHelper();
        vh.addFunction(new PolylinesOverlapWithToleranceIoxPlugin());
        vh.runValidation(new String[]{TEST_DATA}, new String[]{TEST_MODEL});
    }

    @Test
    void parallelLinesWithinToleranceOverlap() {
        // 3 mm apart over 5 m
        assertOverlap("sideBySide");
    }

    @Test
    void rightAngleCrossingDoesNotOverlap() {
        assertNoOverlap("rightAngleCrossing");
    }

    @Test
    void touchingEndpointsDoNotOverlap() {
        assertNoOverlap("endpointTouch");
    }

    @Test
    void overlappingEndsOverlap() {
        // Ends run 3 mm past each other, 3 mm apart
        assertOverlap("endsOverlap");
    }

    @Test
    void tJunctionWithOvershootDoesNotOverlap() {
        // Line B ends 3 mm beyond line A, which has a vertex 2 mm beside the junction
        assertNoOverlap("tJunction");
    }

    @Test
    void crossingWithNearbyVerticesDoesNotOverlap() {
        // 45 degree crossing, both lines have a vertex there, 2 mm apart
        assertNoOverlap("crossingNearVertices");
    }

    @Test
    void arcTouchingLineDoesNotOverlap() {
        // Arc with radius 10 m is within 5 mm of the line over 63 cm
        assertNoOverlap("arcTouchesLine");
    }

    @Test
    void nearlyParallelLongLinesDoNotOverlap() {
        // 100 m lines with ends 1 cm apart, within 5 mm over 50 m
        assertNoOverlap("nearlyParallel");
    }

    @Test
    void nearlyParallelLinesEndingInToleranceNoOverlap() {
        // 100 m lines with ends 3 mm apart
        assertNoOverlap("nearlyParallelEndInTolerance");
    }

    @Test
    void cornerWithOvershootingEndsOverlaps() {
        // Corner of about 79 degrees, both ends run 2 to 3 mm past the other line
        assertOverlap("cornerEndsOverlap");
    }

    @Test
    void middleSegmentOverlap() {
        // Both lines have a segment inside the tolerance, without vertices on line A
        assertOverlap("middleSegmentOverlap");
    }

    @Test
    void cornerAcrossLineNoOverlap() {
        // Line B has a corner that crosses over line A
        assertNoOverlap("cornerAcrossLine");
    }

    @Test
    void endpointGapNoOverlap() {
        // Collinear, line B starts 2 mm after line A ends
        assertNoOverlap("endpointGap");
    }

    @Test
    void cornerGapNoOverlap() {
        // Right-angle corner, line B starts 2 mm beside the end of line A
        assertNoOverlap("cornerGap");
    }

    @Test
    void sectionOverlap() {
        // Both lines have a section inside the tolerance, with one vertex on line A and one on line B
        assertOverlap("sectionOverlap");
    }

    private void assertOverlap(String constraintName) {
        AssertionHelper.assertConstraintErrors(vh, 1, constraintName);
    }

    private void assertNoOverlap(String constraintName) {
        AssertionHelper.assertNoConstraintError(vh, constraintName);
        AssertionHelper.assertLogEventsContainMessage(vh.getInfo(), Pattern.quote(constraintName));
    }
}
