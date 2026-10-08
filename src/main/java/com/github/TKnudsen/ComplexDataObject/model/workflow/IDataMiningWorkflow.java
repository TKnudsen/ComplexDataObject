package com.github.TKnudsen.ComplexDataObject.model.workflow;

import java.util.List;
import java.util.function.Function;

import com.github.TKnudsen.ComplexDataObject.data.features.AbstractFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.Feature;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.IDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.processors.IDataProcessor;
import com.github.TKnudsen.ComplexDataObject.model.transformations.descriptors.IDescriptor;

/**
 * <p>
 * Contract for a fixed, linear data mining pipeline that turns a list of input
 * objects into a list of feature vectors: pre-processors condition the raw
 * objects, a descriptor extracts feature vectors, feature processors refine
 * them, and a distance measure enables subsequent comparison of the resulting
 * feature vectors.
 * </p>
 *
 * <p>
 * "Workflow" here follows the data mining/KDD sense of the word (as in
 * CRISP-DM): a fixed sequence of processing steps applied in one pass, exposed
 * as a plain {@code Function<List<O>, List<FV>>}. It does not orchestrate --
 * there is no branching, scheduling, persisted state across calls, or retry
 * handling, as a workflow engine (e.g. Airflow, BPMN, Temporal) would provide.
 * Implementations are pipelines in that stricter sense; the interface is named
 * for its data mining role, not for orchestration capability.
 * </p>
 *
 * @version 1.05
 * @since 2016
 */
public interface IDataMiningWorkflow<O, F, FV extends AbstractFeatureVector<F, ? extends Feature<F>>>
		extends Function<List<O>, List<FV>> {

	public void addPreProcessor(IDataProcessor<O> preProcessor);

	public void addPreProcessor(IDataProcessor<O> processor, boolean firstPosition);

	public void setDescriptor(IDescriptor<O, FV> descriptor);

	public IDistanceMeasure<FV> getDistanceMeasure();

	public void setDistanceMeasure(IDistanceMeasure<FV> distanceMeasure);

	public void addFeatureProcessor(IDataProcessor<FV> featureProcessor);
}
