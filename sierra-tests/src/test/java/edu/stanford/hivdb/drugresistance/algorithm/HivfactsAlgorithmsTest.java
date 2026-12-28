package edu.stanford.hivdb.drugresistance.algorithm;

import static org.junit.Assert.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.fstrf.stanfordAsiInterpreter.resistance.definition.CommentDefinition;
import org.fstrf.stanfordAsiInterpreter.resistance.definition.Definition;
import org.fstrf.stanfordAsiInterpreter.resistance.evaluate.EvaluatedGene;
import org.fstrf.stanfordAsiInterpreter.resistance.evaluate.EvaluatedResultCommentRule;
import org.junit.Test;

import edu.stanford.hivdb.hivfacts.HIV;
import edu.stanford.hivdb.hivfacts.hiv2.HIV2;
import edu.stanford.hivdb.mutations.MutationSet;
import edu.stanford.hivdb.testutils.TestUtils;
import edu.stanford.hivdb.viruses.Virus;

/**
 * Evaluates the ASI algorithm files published in hivfacts and compares every
 * drug score, level, SIR and triggered comment with the expected results.
 *
 * Each algorithm is parsed again from its XML text, the same way the GraphQL
 * argument customAlgorithms is handled.
 *
 * Algorithms that are newer than the expected results are only required to
 * parse. To add them, run the test and copy the actual results, which are
 * written to testResult/ when the comparison fails.
 */
public class HivfactsAlgorithmsTest {

	private static final String[] HIV1_MUTATIONS = {
		"PR90M,RT184V,RT103N,IN157Q",
		"PR30N,PR88D,RT41L,RT184V,RT215Y,IN140S,IN148H,CA67H,CA74D",
		"PR46I,PR54V,PR82A,PR90M,RT65R,RT138A,IN155H,CA66I",
		"PR50V,PR84V,RT69Insertion,RT151M,RT181C,RT190A,IN263K"
	};

	private static final String[] HIV2_MUTATIONS = {
		"PR54M,PR82F,RT65R,RT184V,IN155H",
		"PR50V,PR84V,PR90M,RT151M,RT215Y,IN148R",
		"PR47A,RT70R,RT111I,IN143C,IN263K"
	};

	private static <T extends Virus<T>> List<String> evaluate(T virus, String[] mutationTexts) {
		List<String> rows = new ArrayList<>();
		for (DrugResistanceAlgorithm<T> published : virus.getDrugResistAlgorithms()) {
			DrugResistanceAlgorithm<T> algorithm = new DrugResistanceAlgorithm<>(
				published.getName(), virus, published.getXMLText());
			for (String mutationText : mutationTexts) {
				MutationSet<T> mutations = MutationSet.parseString(virus, mutationText);
				String results = new AlgorithmComparison<>(mutations, Collections.singletonList(algorithm))
					.getComparisonResults()
					.stream()
					.map(r -> String.format(
						"%s=%s/%s/%s", r.getDrug().getName(), r.getScore(), r.getLevel(), r.getSIR()))
					.sorted()
					.collect(Collectors.joining(" "));
				assertFalse(algorithm.getName() + " has no results for " + mutationText, results.isEmpty());
				rows.add(String.join(
					"\t", algorithm.getName(), mutationText, results, getCommentIds(mutations, algorithm)));
			}
		}
		return rows;
	}

	private static <T extends Virus<T>> String getCommentIds(
		MutationSet<T> mutations, DrugResistanceAlgorithm<T> algorithm
	) {
		Set<String> commentIds = new TreeSet<>();
		mutations.groupByGene().forEach((gene, geneMutations) -> {
			EvaluatedGene evaluated = ASIResultHandler.evalutateGeneMutations(gene, geneMutations, algorithm);
			if (evaluated == null) {
				// the algorithm does not support this gene
				return;
			}
			addCommentIds(commentIds, evaluated.getGeneCommentDefinitions());
			for (EvaluatedResultCommentRule rule : evaluated.getEvaluatedResultCommentRules()) {
				if (rule.getResult()) {
					addCommentIds(commentIds, rule.getDefinitions());
				}
			}
		});
		return commentIds.isEmpty() ? "-" : String.join(" ", commentIds);
	}

	private static void addCommentIds(Set<String> commentIds, Set<Definition> definitions) {
		for (Definition definition : definitions) {
			if (definition instanceof CommentDefinition) {
				commentIds.add(((CommentDefinition) definition).getId());
			}
		}
	}

	private static String getKey(String row) {
		String[] fields = row.split("\t");
		return fields[0] + "\t" + fields[1];
	}

	private static <T extends Virus<T>> void assertResults(
		T virus, String[] mutationTexts, String fileName
	) throws IOException {
		List<String> actual = evaluate(virus, mutationTexts);
		List<String> expected = TestUtils
			.readTestResourceToString("HivfactsAlgorithms/" + fileName)
			.lines()
			.collect(Collectors.toList());
		assertFalse(expected.isEmpty());

		List<String> expectedKeys = expected.stream().map(row -> getKey(row)).collect(Collectors.toList());
		String expectedText = String.join("\n", expected);
		String actualText = actual.stream()
			.filter(row -> expectedKeys.contains(getKey(row)))
			.collect(Collectors.joining("\n"));
		if (!expectedText.equals(actualText)) {
			TestUtils.writeFile(fileName, String.join("\n", actual) + "\n");
		}
		assertEquals(expectedText, actualText);
	}

	@Test
	public void testHIV1Algorithms() throws IOException {
		assertResults(HIV.getInstance(), HIV1_MUTATIONS, "hiv1.tsv");
	}

	@Test
	public void testHIV2Algorithms() throws IOException {
		assertResults(HIV2.getInstance(), HIV2_MUTATIONS, "hiv2.tsv");
	}
}
