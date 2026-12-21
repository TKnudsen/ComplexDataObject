# ToolsLib distance-measure migration

The framework distance contract lives in CDO's `IDistanceMeasure<T>`: smaller
values mean closer objects. Dissimilarities such as squared Euclidean distance
need not satisfy every metric axiom. Similarity scores must not be substituted
for distances without an explicit, reviewed conversion.

For numerical feature vectors, `NumericalFeatureVectorDistanceMeasure` adapts an
`IDistanceMeasure<double[]>`. It delegates the calculation and input policies;
it does not normalize values, truncate coordinates or infer feature alignment.
Callers supply compatible coordinate order, units and preprocessing.

## Inventory and disposition

| Original ToolsLib class | Destination or disposition |
| --- | --- |
| `NumericDistanceMeasure` | Superseded by CDO `IDistanceMeasure<double[]>` and `DoubleDistanceMeasure`; do not introduce another base interface. |
| `DistanceFunctionFactory` | Removed with the legacy package. CDO `DoubleDistanceMeasureTools` covers array distances, including squared error and mean point-pair distance. Similarity names are not silently remapped. |
| `EuclideanDistance` | Existing CDO array implementation; the CDO numerical-feature-vector variant now delegates to it. |
| `ManhattanDistance` | Existing CDO implementation delegates to Apache Commons Math. |
| `ChebyShevDistanceMeasure` | Existing CDO `ChebyshevDistance`. The legacy class accidentally compares the first argument with itself. Its old factory spelling is accepted by CDO as an alias. |
| `SumOfSquaredErrors` | Migrated to CDO with the original `@since 2012`; unequal dimensions are rejected instead of treated as a valid distance. |
| `EuclideanDFTDistance` | Migrated to DMandML with original year 2011; delegates to CDO `MeanPairedEuclideanDistance`. |
| `EuclideanPIPDistance` | Migrated to DMandML with original year 2011; delegates to the same CDO kernel. |
| `DynamicTimeWarping` | DMandML array implementation and feature-vector adapter supply FastDTW with radius. Java-ML has been replaced by standalone FastDTW with compatibility handling for singleton paths and radius-zero recursion. |
| `EuclideanDistanceWeightedWithStopCriterion` | CDO `WeightedEuclideanDistanceMeasure` has an explicit bounded overload; the legacy class was removed. |
| `EarthMoverDistance` | The curve-based intent is implemented by DMandML `CurveTransportDistance`. CDO histogram Earth Mover distance remains separate and unchanged. |
| `CosineDistance` | Legacy class removed. CDO `CosineDistance` implements conventional signed cosine distance, not the original similarity score. |
| `CorrelationCoefficient` | Legacy class removed. CDO `CorrelationDistance` implements `1 - r`. |
| `PearsonCorrelationCoefficient` | Legacy class removed. CDO `AbsoluteCorrelationDistance` implements `1 - abs(r)`. |

## Preserved DFT/PIP calculation

Both original classes average the distances between corresponding 2D points.
An array is split into two halves: `[x0, ..., xn, y0, ..., yn]`. For DFT these
are real and imaginary parts; for PIP these are times and measured values.
The kernel neither extracts points nor aligns different point sets.

The calculation is the mean of the point distances, not the Euclidean norm
of the complete flattened vector. The shared implementation retains this
distinction. Invalid lengths, odd coordinate counts and empty point sets are
rejected instead of returning zero, dropping coordinates or dividing by zero.

If all individual point distances are finite but their sum overflows, the mean
is evaluated using distances normalized by their maximum. Ordinary and
subnormal calculations retain their original accumulation. An individual
infinite point distance remains infinite; undefined point distances still
propagate `NaN`. The fallback avoids overflowing a representable mean without
silently discarding invalid samples.

## Canonical cosine and correlation distances

The three CDO classes provide explicit distance contracts:

| Class | Formula | Range | Interpretation |
| --- | --- | --- | --- |
| `CosineDistance` | `1 - cosineSimilarity` | 0 to 2 | Aligned directions: 0; orthogonal: 1; opposite: 2. Means are not removed. |
| `CorrelationDistance` | `1 - r` | 0 to 2 | Same variation pattern: 0; uncorrelated: 1; reversed: 2. Means are removed. |
| `AbsoluteCorrelationDistance` | `1 - abs(r)` | 0 to 1 | Both perfect positive and negative correlation: 0; uncorrelated: 1. Use explicitly when direction does not matter. |

These are dissimilarities, without a triangle-inequality guarantee. Genuine
negative similarities are retained. Only floating-point excursions beyond -1
or 1 are clamped. Array inputs are never mutated. Independent positive numerical
rescaling protects the computation from overflow and underflow without changing
the direction or correlation; it does not impose feature-wise standardization.

Correlation first subtracts a common input value to preserve small,
representable variations on large offsets, then rescales and removes the
remaining mean. When finite values of opposite signs would overflow during
subtraction, both operands are halved before subtracting. Cosine retains its
uncentered calculation. Regression tests cover large positive and negative
offsets, subnormal variations and differences near the finite range limits.

Use the same adapter for all three numerical feature-vector variants:

```java
IDistanceMeasure<NumericalFeatureVector> cosine =
        new NumericalFeatureVectorDistanceMeasure(new CosineDistance());
IDistanceMeasure<NumericalFeatureVector> correlation =
        new NumericalFeatureVectorDistanceMeasure(new CorrelationDistance());
IDistanceMeasure<NumericalFeatureVector> absoluteCorrelation =
        new NumericalFeatureVectorDistanceMeasure(new AbsoluteCorrelationDistance());
```

The array classes are in `model.distanceMeasure.Double`; the adapter is in
`model.distanceMeasure.featureVector`. `DoubleDistanceMeasureTools` exposes each
class under its explicit distance name. The numerical feature-vector factory's
existing Euclidean default is unchanged.

Empty or nonfinite inputs yield `NaN`. Cosine also returns `NaN` for zero-norm
vectors; correlation also returns `NaN` for constant vectors, even if both inputs
are the same constant vector. Null arrays throw `NullPointerException`; unequal
lengths throw `IllegalArgumentException`. Consumers must reject or exclude
undefined comparisons, rather than treating `NaN` as zero distance. The shared
feature-vector adapter preserves these policies.

### Legacy compatibility

The ToolsLib distance package has been removed after migrating the remaining
distance-package consumers in ClusterAnalysisLib and TimeSeriesLib. Its similarity
names were not silently redirected to CDO's distance definitions. Other ToolsLib
utilities, including distance helpers in `MathTools`, are outside that completed
package migration and remain separate work.

DMandML's cosine compatibility wrapper now delegates to CDO and caps the result at
one. Opposite vectors still have distance 1 there, whereas CDO's canonical signed
cosine distance returns 2. CDO's stable arithmetic improves overflow and underflow
cases; exact preservation of the former cosine rounding is not promised.

DMandML also preserves the historical three-coordinate spherical-angle distance.
Its FastDTW backend replacement was checked against Java-ML before switching:
4,704 comparisons matched bit for bit, including negative and zero radii. Stored
regression fixtures retain representative results without a Java-ML test
dependency. The obsolete dependency, bundled artifact and local Maven repository
profile have been removed from DMandML.

The new classes retain source-recorded years: cosine 2013, signed correlation
2011, and absolute correlation 2011. These dates preserve their ToolsLib origins
without carrying over the original similarity-as-distance mistakes. Existing
DMandML cosine documentation records 2019, the year its class first appears in
Git history. Existing CDO and DMandML numerical routines were not replaced by
legacy ToolsLib formulas.

## Bounded weighted Euclidean distance

The existing CDO `WeightedEuclideanDistanceMeasure` now supports:

```java
double exact = measure.getDistance(first, second);
double candidate = measure.getDistance(first, second, maxDistance);
```

The two-argument implementation is unchanged. The new overload uses a per-call
bound in ordinary distance units, not squared-distance units. Distances at or
below the bound are returned exactly. A distance above the bound returns
`Double.POSITIVE_INFINITY`, never the threshold itself. Positive infinity as
the bound delegates directly to the original unbounded implementation.

Internally, the squared partial sum is compared with the squared bound. An
additional check in ordinary distance units preserves equality at floating-point
boundaries. No mutable cutoff or square-root suppression flag was introduced.

Finite-bound calls validate all weights and the configured missing-value
contribution as finite and nonnegative before abandoning accumulation. This
ensures a later negative contribution cannot invalidate the stopping decision.
Missing values retain CDO's existing weighted contribution, including its default
0.5 setting; ToolsLib's missing-value handling was not substituted.

Negative and NaN bounds are rejected. Zero bounds retain exact zero distances.
Exceptional input arithmetic that could produce an undefined exact result uses
the existing full calculation, so abandonment does not hide a later NaN. The
positive-infinity result is a pruning signal for bounded candidate searches;
it must not be stored as an exact distance in an analysis matrix.

The 2011 ToolsLib stopping idea is retained, but its mixed-unit cutoff and
JVM-termination behavior are not copied. The existing CDO class keeps its own
original `@since 2016`. ClusterAnalysisLib and TimeSeriesLib now use the CDO
and DMandML replacements for their migrated distance-package dependencies.

## Curve transport versus histogram transport

DMandML `CurveTransportDistance` implements the curve-based transport intent
using floating-point normalized index coordinates, CDO ground distances and
Commons Math's `SimplexSolver`. It compares equal-mass samples and reports mean
transport cost. It does not implement histogram-mass distance or temporal path
constraints. Realistic-size checks and an independent assignment solver were
used to validate its results; memory guards bound the dense optimization problem.

CDO's existing Earth Mover class continues to delegate to Commons Math's
histogram-mass distance. These distinct data models do not share a migration
alias merely because the former ToolsLib class used the Earth Mover name.

## Dates, dependencies and release safety

The migrated squared-error class retains year 2012 from its original header.
The DFT/PIP wrappers and their shared calculation retain year 2011 from their
original headers. Existing CDO headers retain their own original years. The new
generic feature-vector adapter is new work from 2026.

The fourteen legacy ToolsLib distance classes and its direct Java-ML dependency
have been removed. ToolsLib's remaining utility classes are retained. Clean
verification of CDO, DMandML, ToolsLib, ClusterAnalysisLib and TimeSeriesLib passed
after the migration; the migrated consumer tests exercise the replacement APIs.

Compatibility note: CDO's numerical-feature-vector Euclidean distance now rejects
unequal dimensions instead of silently comparing only their common prefix. Its
shared array delegate returns `NaN` for null input, whereas the former
feature-vector implementation threw. The factory still selects Euclidean distance
by default. Callers must supply aligned feature coordinates.

These CDO changes are prepared as version 0.3.2, and DMandML now declares
that dependency. Version 0.3.2 must be published before public DMandML
publication. Published CDO 0.3.1 remains unchanged and does not contain the
new classes. Verification uses a temporary Maven reactor containing the
working CDO and DMandML projects, without installing or publishing artifacts.
