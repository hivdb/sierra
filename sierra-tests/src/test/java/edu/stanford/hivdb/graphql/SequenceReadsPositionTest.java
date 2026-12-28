package edu.stanford.hivdb.graphql;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import edu.stanford.hivdb.hivfacts.HIV;
import graphql.ExecutionResult;
import graphql.GraphQL;

public class SequenceReadsPositionTest {

	private static final GraphQL graphQL =
		GraphQL.newGraphQL(SierraSchema.makeSchema(HIV.getInstance())).build();

	/** Analyzes one PR read per given position and returns the only result. */
	@SuppressWarnings("unchecked")
	private static Map<String, Object> analyze(int... positions) {
		List<String> reads = new ArrayList<>();
		for (int position : positions) {
			reads.add(String.format(
				"{gene: PR, position: %d, totalReads: 100, " +
				"allCodonReads: [{codon: \"AAA\", reads: 100}]}",
				position
			));
		}
		ExecutionResult result = graphQL.execute(String.format(
			"{ sequenceReadsAnalysis(sequenceReads: [{" +
			"name: \"test\", strain: HIV1, allReads: [%s]}]) { " +
			"assembledConsensus " +
			"availableGenes { name } " +
			"bestMatchingSubtype { display } " +
			"codonReadsCoverage { position } " +
			"allGeneSequenceReads { firstAA lastAA alignedNAs } " +
			"} }",
			String.join(", ", reads)
		));
		assertTrue(result.getErrors().toString(), result.getErrors().isEmpty());
		Map<String, Object> data = result.getData();
		return ((List<Map<String, Object>>) data.get("sequenceReadsAnalysis")).get(0);
	}

	@Test
	public void testOnlyOutOfRangePositions() {
		int prSize = HIV.getInstance().getGene("HIV1PR").getAASize();
		for (int position : new int[] {
			Integer.MIN_VALUE, -1, 0, prSize + 1, Integer.MAX_VALUE
		}) {
			Map<String, Object> result = analyze(position);
			assertEquals("", result.get("assembledConsensus"));
			assertEquals(List.of(), result.get("availableGenes"));
			assertEquals(List.of(), result.get("codonReadsCoverage"));
			assertEquals(List.of(), result.get("allGeneSequenceReads"));
		}
	}

	@Test
	public void testOutOfRangePositionsDoNotAffectValidOnes() {
		int prSize = HIV.getInstance().getGene("HIV1PR").getAASize();
		Map<String, Object> expected = analyze(1, 50, prSize);
		assertEquals(3, ((List<?>) expected.get("codonReadsCoverage")).size());
		assertEquals(expected, analyze(
			Integer.MIN_VALUE, 0, 1, 50, prSize, prSize + 1, Integer.MAX_VALUE
		));
	}

}
