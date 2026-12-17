package ch.geowerkstatt.ilivalidator.extensions.functions;

import ch.interlis.iom.IomObject;
import ch.interlis.iom_j.itf.impl.jtsext.geom.CompoundCurve;
import ch.interlis.iom_j.itf.impl.jtsext.geom.CurveSegment;
import ch.interlis.iox.IoxException;
import ch.interlis.iox_j.jts.Iox2jtsext;
import ch.interlis.iox_j.validator.Value;
import com.vividsolutions.jts.algorithm.distance.DiscreteHausdorffDistance;
import com.vividsolutions.jts.geom.Coordinate;
import com.vividsolutions.jts.geom.Envelope;
import com.vividsolutions.jts.geom.LineString;
import com.vividsolutions.jts.index.strtree.STRtree;
import com.vividsolutions.jts.linearref.LengthIndexedLine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public final class PolylinesOverlapWithToleranceIoxPlugin extends BaseInterlisFunction {
    private static final Map<HasOverlapKey, Boolean> HAS_OVERLAP_CACHE = new HashMap<>();

    private static final double EPSILON = 1e-6;

    @Override
    public String getQualifiedIliName() {
        return "GeoW_FunctionsExt.PolylinesOverlapWithTolerance";
    }

    @Override
    protected void resetCaches() {
        HAS_OVERLAP_CACHE.clear();
    }

    @Override
    protected Value evaluateInternal(String validationKind, String usageScope, IomObject contextObject, Value[] arguments) {
        Value argObjects = arguments[0];
        Value argPath = arguments[1];
        Value argTolerance = arguments[2];

        if (argObjects.isUndefined()) {
            return Value.createSkipEvaluation();
        }

        if (argObjects.getComplexObjects() == null) {
            return Value.createUndefined();
        }

        double tolerance;
        try {
            tolerance = argTolerance.getNumeric();
        } catch (IllegalArgumentException e) {
            logger.addEvent(logger.logErrorMsg("Tolerance of " + getQualifiedIliName() + " must be a number."));
            return Value.createSkipEvaluation();
        }
        if (tolerance < 0) {
            logger.addEvent(logger.logErrorMsg("Tolerance of " + getQualifiedIliName() + " must not be negative."));
            return Value.createSkipEvaluation();
        }

        Collection<IomObject> polylineObjects = EvaluationHelper.evaluateObjectPath(td, validator, argObjects, argPath, contextObject, usageScope);

        Collection<IomObject> inputObjects = argObjects.getComplexObjects();
        List<String> objectIds = inputObjects.stream().map(IomObject::getobjectoid).collect(Collectors.toList());
        boolean hasObjectIds = objectIds.stream().allMatch(Objects::nonNull);
        if (!hasObjectIds) {
            List<CompoundCurve> lines = convertToJTSLines(polylineObjects);
            return new Value(hasOverlap(lines, tolerance));
        }

        HasOverlapKey key = new HasOverlapKey(objectIds, argPath.isUndefined() ? null : argPath.getValue(), tolerance);

        boolean overlap = HAS_OVERLAP_CACHE.computeIfAbsent(key, k -> {
            logger.addEvent(logger.logDetailInfoMsg("Calculating {0} for key {1}", getQualifiedIliName(), k.toString()));
            List<CompoundCurve> lines = convertToJTSLines(polylineObjects);
            return hasOverlap(lines, tolerance);
        });
        return new Value(overlap);
    }

    private List<CompoundCurve> convertToJTSLines(Collection<IomObject> polylines) {
        return polylines.stream()
                .map(line -> {
                    try {
                        return Iox2jtsext.polyline2JTS(line, false, 0);
                    } catch (IoxException e) {
                        logger.addEvent(logger.logErrorMsg("Could not calculate {0}", getQualifiedIliName()));
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private static boolean hasOverlap(List<CompoundCurve> curves, double tolerance) {
        if (curves.size() <= 1) {
            return false;
        }

        List<IndexedLine> lines = new ArrayList<>();
        STRtree tree = new STRtree();
        for (CompoundCurve curve : curves) {
            IndexedLine line = new IndexedLine(lines.size(), curve);
            lines.add(line);
            tree.insert(line.envelope, line);
        }

        for (IndexedLine line : lines) {
            Envelope searchEnvelope = new Envelope(line.envelope);
            searchEnvelope.expandBy(tolerance);
            for (Object candidate : tree.query(searchEnvelope)) {
                IndexedLine other = (IndexedLine) candidate;
                // Compare each pair only once
                if (other.id > line.id && runAlongside(line, other, tolerance)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Two lines run alongside each other if, between two vertices lying within the tolerance of the other line,
     * both lines stay within the tolerance of each other. Such a stretch must be longer than the tolerance,
     * unless both lines end in it and their ends run past each other (e.g. overshooting by a few millimeters).
     * Only real vertices count, never points of stroked arcs: an arc touching a line or two long, nearly parallel
     * lines without vertices within the tolerance do not overlap.
     */
    private static boolean runAlongside(IndexedLine a, IndexedLine b, double tolerance) {
        List<Anchor> anchors = new ArrayList<>();
        for (Vertex vertex : a.vertices) {
            if (b.isWithinDistance(vertex.coordinate, tolerance)) {
                anchors.add(new Anchor(vertex.coordinate, vertex.position, b.indexed.project(vertex.coordinate)));
            }
        }
        for (Vertex vertex : b.vertices) {
            if (a.isWithinDistance(vertex.coordinate, tolerance)) {
                anchors.add(new Anchor(vertex.coordinate, a.indexed.project(vertex.coordinate), vertex.position));
            }
        }

        for (int i = 0; i < anchors.size(); i++) {
            for (int j = i + 1; j < anchors.size(); j++) {
                if (isOverlappingStretch(a, b, anchors.get(i), anchors.get(j), tolerance)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isOverlappingStretch(IndexedLine a, IndexedLine b, Anchor start, Anchor end, double tolerance) {
        // Lines touching in a single point do not overlap
        if (start.coordinate.distance(end.coordinate) <= EPSILON) {
            return false;
        }

        LineString stretchOnA = (LineString) a.indexed.extractLine(start.positionOnA, end.positionOnA);
        LineString stretchOnB = (LineString) b.indexed.extractLine(start.positionOnB, end.positionOnB);
        if (DiscreteHausdorffDistance.distance(stretchOnA, stretchOnB) > tolerance + EPSILON) {
            return false;
        }

        if (stretchOnA.getLength() > tolerance && stretchOnB.getLength() > tolerance) {
            return true;
        }
        if (!a.endsAt(start.positionOnA, end.positionOnA) || !b.endsAt(start.positionOnB, end.positionOnB)) {
            return false;
        }

        // Ends separated by a gap give a stretch without length on both lines
        return stretchOnA.getLength() > EPSILON && stretchOnB.getLength() > EPSILON;
    }

    /**
     * A polyline with arcs stroked, knowing the positions of its real vertices (segment start and end points) along it.
     */
    private static final class IndexedLine {
        private final int id;
        private final LineString geometry;
        private final LengthIndexedLine indexed;
        private final List<Vertex> vertices;
        private final Envelope envelope;

        IndexedLine(int id, CompoundCurve curve) {
            this.id = id;

            List<Coordinate> coordinates = new ArrayList<>();
            List<Vertex> realVertices = new ArrayList<>();
            double position = 0;
            for (CurveSegment segment : curve.getSegments()) {
                Coordinate[] segmentCoordinates = segment.getCoordinates();
                if (coordinates.isEmpty()) {
                    coordinates.add(segmentCoordinates[0]);
                    realVertices.add(new Vertex(segmentCoordinates[0], 0));
                }
                for (int i = 1; i < segmentCoordinates.length; i++) {
                    position += segmentCoordinates[i - 1].distance(segmentCoordinates[i]);
                    coordinates.add(segmentCoordinates[i]);
                }
                realVertices.add(new Vertex(segmentCoordinates[segmentCoordinates.length - 1], position));
            }

            this.geometry = curve.getFactory().createLineString(coordinates.toArray(new Coordinate[0]));
            this.indexed = new LengthIndexedLine(geometry);
            this.vertices = realVertices;
            this.envelope = geometry.getEnvelopeInternal();
        }

        boolean isWithinDistance(Coordinate coordinate, double distance) {
            return geometry.isWithinDistance(geometry.getFactory().createPoint(coordinate), distance + EPSILON);
        }

        boolean endsAt(double position1, double position2) {
            return isEnd(position1) || isEnd(position2);
        }

        private boolean isEnd(double position) {
            return position <= EPSILON || position >= geometry.getLength() - EPSILON;
        }
    }

    private static final class Vertex {
        private final Coordinate coordinate;
        private final double position;

        Vertex(Coordinate coordinate, double position) {
            this.coordinate = coordinate;
            this.position = position;
        }
    }

    /**
     * A vertex of one line lying within the tolerance of the other line, with its positions along both lines.
     */
    private static final class Anchor {
        private final Coordinate coordinate;
        private final double positionOnA;
        private final double positionOnB;

        Anchor(Coordinate coordinate, double positionOnA, double positionOnB) {
            this.coordinate = coordinate;
            this.positionOnA = positionOnA;
            this.positionOnB = positionOnB;
        }
    }

    private static final class HasOverlapKey {
        private final List<String> objectIds;
        private final String attributeName;
        private final double tolerance;

        HasOverlapKey(List<String> objectIds, String attributeName, double tolerance) {
            this.objectIds = objectIds;
            this.attributeName = attributeName;
            this.tolerance = tolerance;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            HasOverlapKey that = (HasOverlapKey) o;
            return Objects.equals(objectIds, that.objectIds) && Objects.equals(attributeName, that.attributeName) && tolerance == that.tolerance;
        }

        @Override
        public int hashCode() {
            return Objects.hash(objectIds, attributeName, tolerance);
        }

        @Override
        public String toString() {
            return "HasOverlapKey{"
                    + "objectIds=[" + String.join(", ", objectIds)
                    + "], attributeName='" + attributeName + '\''
                    + ", tolerance=" + tolerance
                    + '}';
        }
    }
}
