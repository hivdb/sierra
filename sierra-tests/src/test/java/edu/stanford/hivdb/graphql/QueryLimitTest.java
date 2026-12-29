/*

    Copyright (C) 2026 Stanford HIVDB team

    Sierra is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    Sierra is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package edu.stanford.hivdb.graphql;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import edu.stanford.hivdb.hivfacts.HIV;
import edu.stanford.hivdb.hivfacts.hiv2.HIV2;
import graphql.ErrorType;
import graphql.ExceptionWhileDataFetching;
import graphql.ExecutionInput;
import graphql.ExecutionResult;
import graphql.GraphQL;
import graphql.GraphQLError;

public class QueryLimitTest {

	private static final GraphQL HIV_GRAPHQL = SierraSchema.makeGraphQL(HIV.getInstance());

	private static ExecutionResult execute(String query, Map<String, Object> variables) {
		return HIV_GRAPHQL.execute(
			ExecutionInput.newExecutionInput().query(query).variables(variables).build());
	}

	private static ExecutionResult execute(String query) {
		return execute(query, Collections.emptyMap());
	}

	private static void assertAllowed(String query) {
		ExecutionResult result = execute(query);
		assertTrue(result.getErrors().toString(), result.getErrors().isEmpty());
	}

	private static void assertRejected(String expectedMessage, String query) {
		ExecutionResult result = execute(query);
		assertNull(result.getData());
		assertEquals(result.getErrors().toString(), 1, result.getErrors().size());
		String message = result.getErrors().get(0).getMessage();
		assertTrue(message, message.contains(expectedMessage));
	}

	/**
	 * The resource folder has the queries sent by HIVDB web pages (icosa and
	 * hivdb-frontend), GraphiQL and sierrapy. None of them may be rejected.
	 */
	@Test
	public void testClientQueriesAllowed() throws Exception {
		Map<String, Object> variables = new HashMap<>();
		variables.put("sequences", Collections.emptyList());
		variables.put("allSequenceReads", Collections.emptyList());
		variables.put("sequenceReads", Collections.emptyList());
		variables.put("patterns", Collections.emptyList());
		variables.put("patternNames", Collections.emptyList());
		variables.put("mutations", Collections.emptyList());
		variables.put("includeGenes", List.of("PR", "RT", "IN"));
		variables.put("geneNames", List.of("PR", "RT", "IN"));

		File[] files = new File(getClass().getResource("/graphqlQueries").toURI()).listFiles();
		assertTrue(files.length > 0);
		for (File file : files) {
			ExecutionResult result = execute(Files.readString(file.toPath()), variables);
			for (GraphQLError error : result.getErrors()) {
				// Resolver errors are acceptable: `currentProgramVersion`
				// needs a resource which only exists in the web service
				assertTrue(
					file.getName() + ": " + error.getMessage(),
					error instanceof ExceptionWhileDataFetching);
			}
		}
	}

	@Test
	public void testRepeatedTypeWithoutListAllowed() {
		assertAllowed("{ genes { drugClasses { name drugs { name drugClass { name fullName } } } } }");
		assertAllowed("{ genes { name drugClasses { name mutationTypes gene { name mutationTypes } } } }");
	}

	@Test
	public void testCyclicSelectionRejected() {
		assertRejected(
			"list field 'drugs' is selected on type 'DrugClass'",
			"{ genes { drugClasses { drugs { drugClass { drugs { name } } } } } }");
		assertRejected(
			"list field 'drugClasses' is selected on type 'Gene'",
			"{ genes { drugClasses { gene { drugClasses { name } } } } }");
		assertRejected(
			"list field 'drugResistMutations' is selected on type 'DrugClass'",
			"{ genes { drugClasses { drugs { drugClass { drugResistMutations { text } } } } } }");
		assertRejected(
			"Cyclic selection",
			"{ viewer { genes { drugClasses { gene { drugClasses { name } } } } } }");
		// graphql-java has its own check for introspection queries
		assertRejected(
			"not asking for introspection in good faith",
			"{ __schema { types { fields { type { fields { name } } } } } }");
	}

	@Test
	public void testCyclicSelectionInFragmentsRejected() {
		assertRejected(
			"Cyclic selection",
			"{ genes { drugClasses { ...F1 } } } " +
			"fragment F1 on DrugClass { drugs { ... on Drug { drugClass { ...F2 } } } } " +
			"fragment F2 on DrugClass { ... { aliased: drugs { name } } }");
	}

	@Test
	public void testTooManyFieldsRejected() {
		StringBuilder query = new StringBuilder("{");
		for (int i = 0; i < 250; i ++) {
			query.append(String.format(" g%d: genes { name }", i));
		}
		assertAllowed(query + " }");
		assertRejected("Too many fields", query + " extra: genes { name } }");
	}

	@Test(timeout = 10000)
	public void testNestedFragmentsRejected() {
		int depth = 40;
		StringBuilder query = new StringBuilder("{ genes { ...F0 } }");
		for (int i = 0; i < depth; i ++) {
			query.append(String.format(" fragment F%d on Gene { ...F%d ...F%d }", i, i + 1, i + 1));
		}
		query.append(String.format(" fragment F%d on Gene { name }", depth));
		assertRejected("Too many fields", query.toString());
	}

	@Test
	public void testRecursiveFragmentsRejected() {
		assertRejected(
			"Too many fields",
			"{ genes { ...F } } fragment F on Gene { name ...F }");
	}

	@Test(timeout = 10000)
	public void testTooManyTokensRejected() {
		assertRejected(
			"More than 100,000",
			"{ genes { name " + "@skip(if: false) ".repeat(16000) + "} }");
	}

	/**
	 * graphql-java accepts 15,000 tokens and 1 MB by default, which is less
	 * than what clients need for writing reads or sequences in the query.
	 */
	@Test
	public void testLargeInlineInputAllowed() {
		String positions = "{gene: PR, position: 30, totalReads: 10, allCodonReads: [{codon: \"AAT\", reads: 10}]} ".repeat(1000);
		assertAllowed(
			"{ sequenceReadsAnalysis(sequenceReads: [{name: \"test\", strain: HIV1, allReads: [" +
			positions + "]}]) { name } }");
		assertAllowed(
			"{ sequenceAnalysis(sequences: [{header: \"test\", sequence: \"" +
			"N".repeat(2000000) + "\"}]) { inputSequence { header } } }");
	}

	@Test
	public void testMissingFragmentReported() {
		ExecutionResult result = execute("{ genes { ...Missing } }");
		assertEquals(ErrorType.ValidationError, result.getErrors().get(0).getErrorType());
	}

	@Test
	public void testHIV2Limited() {
		ExecutionResult result = SierraSchema.makeGraphQL(HIV2.getInstance())
			.execute("{ genes { drugClasses { gene { drugClasses { name } } } } }");
		assertEquals(1, result.getErrors().size());
	}

	private static ExecutionResult executeHistogram(String selection) {
		return execute(
			"{ sequenceReadsAnalysis(sequenceReads: [{" +
			"  name: \"test\", strain: HIV1, allReads: [" +
			"    {gene: PR, position: 30, totalReads: 1000, allCodonReads: [" +
			"      {codon: \"AAT\", reads: 1000}" +
			"    ]}" +
			"  ]" +
			"}]) { " + selection + " } }");
	}

	private static void assertHistogramAllowed(String selection) {
		ExecutionResult result = executeHistogram(selection);
		assertTrue(result.getErrors().toString(), result.getErrors().isEmpty());
	}

	private static void assertHistogramRejected(String selection) {
		ExecutionResult result = executeHistogram(selection);
		assertEquals(result.getErrors().toString(), 1, result.getErrors().size());
		String message = result.getErrors().get(0).getMessage();
		assertTrue(message, message.contains("Number of histogram bins"));
	}

	@Test
	public void testHistogramBinsLimit() {
		assertHistogramAllowed("histogram { usualSites { count } }");
		assertHistogramAllowed("histogram(numBins: 200) { usualSites { count } }");
		assertHistogramRejected("histogram(numBins: 201) { usualSites { count } }");
		assertHistogramRejected("histogram(numBins: -1) { usualSites { count } }");

		String ticks = String.join(",", Collections.nCopies(201, "0.01"));
		assertHistogramRejected("histogram(binTicks: [" + ticks + "]) { usualSites { count } }");

		String cutoffs = String.join(",", Collections.nCopies(201, "16"));
		assertHistogramAllowed("histogramByCodonReads(codonReadsCutoffs: [16, 32]) { usualSites { count } }");
		assertHistogramRejected("histogramByCodonReads(codonReadsCutoffs: [" + cutoffs + "]) { usualSites { count } }");
	}
}
