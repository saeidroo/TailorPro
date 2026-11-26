package ir.tailorpro.app

import kotlin.math.abs

/** نوع منشأ یک یال در گراف تقسیم‌بندی صفحهٔ الگو. */
enum class PatternSubdivisionSourceKind {
    CONTOUR_EDGE,
    INTERNAL_LINE,
    INTERNAL_PATH,
    GENERATED_CUT
}

/**
 * نگاشت دقیق یک یال توپولوژیک به قطعه‌ای از segment منبع.
 * پارامترها می‌توانند کاهشی باشند تا جهت معکوس نیز بدون ابهام ثبت شود.
 */
data class PatternSubdivisionSourceRef(
    val kind: PatternSubdivisionSourceKind,
    val sourceId: String,
    val segmentIndex: Int,
    val startT: Double,
    val endT: Double
) {
    init {
        require(sourceId.isNotBlank())
        require(segmentIndex >= 0)
        require(startT.isFinite() && endT.isFinite())
        require(startT in 0.0..1.0 && endT in 0.0..1.0 && startT != endT)
    }
}

/** رأس پایدار در subdivision؛ مختصات بر حسب سانتی‌متر است. */
data class PatternSubdivisionVertex(
    val id: String,
    val point: PatternPointCm
)

/**
 * یال جهت‌دار گراف. leftFaceId/rightFaceId نسبت به جهت startVertexId → endVertexId
 * تعریف می‌شوند. null یعنی آن سمت به face محدودشده‌ای در این subdivision تعلق ندارد.
 */
data class PatternSubdivisionEdge(
    val id: String,
    val startVertexId: String,
    val endVertexId: String,
    val geometry: PatternSegment,
    val source: PatternSubdivisionSourceRef,
    val leftFaceId: String? = null,
    val rightFaceId: String? = null
)

/** استفادهٔ جهت‌دار از یک یال در چرخهٔ مرز face. */
data class PatternSubdivisionBoundaryUse(
    val edgeId: String,
    val forward: Boolean
)

/** یک face محدودشده با چرخهٔ مرتب و بستهٔ نیم‌لبه‌ها. */
data class PatternSubdivisionFace(
    val id: String,
    val boundary: List<PatternSubdivisionBoundaryUse>
)

/**
 * گراف تقسیم‌بندی صفحهٔ یک قطعهٔ الگو.
 *
 * این IR فقط اتصال، منشأ هندسه و مالکیت سمت چپ/راست را ثبت می‌کند؛
 * ساخت خودکار گراف از خطوط ترسیم، تشخیص تقاطع منحنی‌ها و عملیات چرخش در دامنهٔ آن نیستند.
 */
data class PatternSubdivisionGraph(
    val vertices: List<PatternSubdivisionVertex>,
    val edges: List<PatternSubdivisionEdge>,
    val faces: List<PatternSubdivisionFace>
)

data class PatternSubdivisionGraphValidation(
    val errors: List<String>,
    val vertexCount: Int,
    val edgeCount: Int,
    val faceCount: Int
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * اعتبارسنجی ساختاری subdivision بدون snapping یا حدس مالکیت.
 * صحت تقاطع‌های هندسی و planar embedding باید در مرحلهٔ بعدی بررسی شود.
 */
object PatternSubdivisionGraphValidator {
    fun validate(
        graph: PatternSubdivisionGraph,
        toleranceCm: Double = 1e-7,
        minimumFaceAreaCm2: Double = 1e-8
    ): PatternSubdivisionGraphValidation {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(minimumFaceAreaCm2.isFinite() && minimumFaceAreaCm2 >= 0.0)
        val errors = mutableListOf<String>()

        fun uniqueIds(ids: List<String>, label: String) {
            if (ids.any(String::isBlank)) errors += "$label contains a blank identifier."
            if (ids.distinct().size != ids.size) errors += "$label contains duplicate identifiers."
        }
        uniqueIds(graph.vertices.map { it.id }, "Vertices")
        uniqueIds(graph.edges.map { it.id }, "Edges")
        uniqueIds(graph.faces.map { it.id }, "Faces")

        val vertices = graph.vertices.associateBy { it.id }
        val edges = graph.edges.associateBy { it.id }
        val faces = graph.faces.associateBy { it.id }

        graph.vertices.forEach { vertex ->
            if (!vertex.point.isFinite()) errors += "Vertex ${vertex.id} has non-finite coordinates."
        }

        graph.edges.forEach { edge ->
            val start = vertices[edge.startVertexId]
            val end = vertices[edge.endVertexId]
            if (start == null || end == null) {
                errors += "Edge ${edge.id} references a missing endpoint vertex."
            } else {
                if (start.point.distanceTo(edge.geometry.start) > toleranceCm ||
                    end.point.distanceTo(edge.geometry.end) > toleranceCm) {
                    errors += "Edge ${edge.id} geometry does not match its directed endpoint vertices."
                }
            }
            if (!edge.geometry.start.isFinite() || !edge.geometry.end.isFinite()) {
                errors += "Edge ${edge.id} has non-finite geometry."
            }
            if (edge.startVertexId == edge.endVertexId) {
                errors += "Edge ${edge.id} cannot start and end at the same vertex."
            }
            if (edge.leftFaceId != null && edge.leftFaceId !in faces) {
                errors += "Edge ${edge.id} references a missing left face."
            }
            if (edge.rightFaceId != null && edge.rightFaceId !in faces) {
                errors += "Edge ${edge.id} references a missing right face."
            }
            if (edge.leftFaceId != null && edge.leftFaceId == edge.rightFaceId) {
                errors += "Edge ${edge.id} cannot bound the same face on both sides."
            }
        }

        val faceUses = mutableMapOf<Pair<String, Boolean>, Int>()
        graph.faces.forEach { face ->
            if (face.id.isBlank()) errors += "Face identifier cannot be blank."
            if (face.boundary.size < 3) {
                errors += "Face ${face.id} must have at least three directed boundary uses."
                return@forEach
            }
            val directedVertices = mutableListOf<String>()
            face.boundary.forEachIndexed { index, use ->
                val edge = edges[use.edgeId]
                if (edge == null) {
                    errors += "Face ${face.id} references missing edge ${use.edgeId}."
                    return@forEachIndexed
                }
                val expectedFace = if (use.forward) edge.leftFaceId else edge.rightFaceId
                if (expectedFace != face.id) {
                    errors += "Face ${face.id} does not own the selected side of edge ${edge.id}."
                }
                val key = edge.id to use.forward
                faceUses[key] = (faceUses[key] ?: 0) + 1
                val from = if (use.forward) edge.startVertexId else edge.endVertexId
                val to = if (use.forward) edge.endVertexId else edge.startVertexId
                val next = face.boundary[(index + 1) % face.boundary.size]
                val nextEdge = edges[next.edgeId]
                if (nextEdge == null) {
                    errors += "Face ${face.id} has a boundary use of a missing edge."
                } else {
                    val nextFrom = if (next.forward) nextEdge.startVertexId else nextEdge.endVertexId
                    if (to != nextFrom) {
                        errors += "Face ${face.id} boundary is disconnected between ${edge.id} and ${next.edgeId}."
                    }
                }
                directedVertices += from
            }
            val faceEdges = face.boundary.mapNotNull { edges[it.edgeId] }
            // Endpoint shoelace area is exact only when every boundary segment is linear.
            // Curved-face area needs a curve-aware integral and is deliberately not guessed here.
            if (faceEdges.size == face.boundary.size &&
                faceEdges.all { it.geometry is PatternSegment.Line }) {
                val polygon = directedVertices.mapNotNull { vertices[it]?.point }
                if (polygon.size == directedVertices.size && polygon.size >= 3) {
                    var twiceArea = 0.0
                    polygon.indices.forEach { i ->
                        val a = polygon[i]
                        val b = polygon[(i + 1) % polygon.size]
                        twiceArea += a.x * b.y - b.x * a.y
                    }
                    if (!twiceArea.isFinite() || abs(twiceArea) * 0.5 <= minimumFaceAreaCm2) {
                        errors += "Face ${face.id} has zero or negligible signed area."
                    }
                }
            }
        }

        graph.edges.forEach { edge ->
            if (edge.leftFaceId != null && faceUses[edge.id to true] != 1) {
                errors += "Left face ownership of edge ${edge.id} is not represented exactly once."
            }
            if (edge.rightFaceId != null && faceUses[edge.id to false] != 1) {
                errors += "Right face ownership of edge ${edge.id} is not represented exactly once."
            }
        }

        return PatternSubdivisionGraphValidation(
            errors = errors.distinct(),
            vertexCount = graph.vertices.size,
            edgeCount = graph.edges.size,
            faceCount = graph.faces.size
        )
    }
}
