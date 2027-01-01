package edu.stanford.hivdb.graphql;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import edu.stanford.hivdb.graphql.ApiSnapshot;
import edu.stanford.hivdb.hivfacts.HIV;
import edu.stanford.hivdb.hivfacts.hiv2.HIV2;

/**
 * Guards what API clients see: the schema, and answers with every field.
 *
 * The expected files are in `src/test/resources/expected`. After an intended
 * change, run this test once with UPDATE_EXPECTED=1 and check the difference
 * before the commit.
 */
public class HivApiTest {

	private static final ApiSnapshot hiv1 = new ApiSnapshot(HIV.getInstance(), "hiv1", "HIVDB_9_8", "ANRS_33", "Rega_10_0");
	private static final ApiSnapshot hiv2 = new ApiSnapshot(HIV2.getInstance(), "hiv2");

	/** A reference sequence with some codons replaced: DRMs, an insertion, a stop codon, a mixture, a frame shift */
	private static String readSequence(String fileName) throws IOException {
		try (InputStream stream = HivApiTest.class.getResourceAsStream("/apiSequences/" + fileName)) {
			return new String(stream.readAllBytes(), StandardCharsets.UTF_8).replaceAll("\\s", "");
		}
	}

	private static Map<String, Object> reads(String gene, int position, Map<String, Integer> codons) {
		return Map.of(
			"gene", gene,
			"position", position,
			"totalReads", codons.values().stream().mapToInt(n -> n).sum(),
			"allCodonReads", codons.entrySet().stream().sorted(Map.Entry.comparingByKey())
				.map(codon -> Map.of("codon", codon.getKey(), "reads", codon.getValue())).toList());
	}

	/** The service does this when it starts, so it must not fail */
	@Test
	public void testPreload() {
		HIV.getInstance().preload();
		HIV2.getInstance().preload();
	}

	@Test
	public void testSchemaOfHIV1() throws IOException {
		hiv1.assertSchema("schema.graphqls");
	}

	@Test
	public void testAllFieldsOfSequenceOfHIV1() throws IOException {
		hiv1.assertSequence("sequence-analysis.json", readSequence("hiv1.txt"));
	}

	@Test
	public void testAllFieldsOfReadsOfHIV1() throws IOException {
		hiv1.assertReads("sequence-reads-analysis.json", "HIV1", List.of(
			reads("PR", 30, Map.of("AAT", 900, "GAT", 100)),
			reads("PR", 46, Map.of("ATG", 1000)),
			reads("RT", 88, Map.of("TAG", 30, "TGG", 970)),
			reads("RT", 184, Map.of("ATG", 500, "GTG", 500)),
			reads("IN", 148, Map.of("CAA", 600, "CAT", 400))));
	}

	@Test
	public void testAllFieldsOfMutationsOfHIV1() throws IOException {
		hiv1.assertMutations("mutations-analysis.json", List.of("PR:M46I", "RT:M184V", "RT:T69TSS", "IN:Q148H", "CA:M66I"));
	}

	@Test
	public void testAllFieldsOfGeneOfHIV1() throws IOException {
		hiv1.assertGene("gene.json", "IN");
	}

	@Test
	public void testSchemaOfHIV2() throws IOException {
		hiv2.assertSchema("schema.graphqls");
	}

	@Test
	public void testAllFieldsOfSequenceOfHIV2() throws IOException {
		hiv2.assertSequence("sequence-analysis.json", readSequence("hiv2.txt"));
	}

	@Test
	public void testAllFieldsOfReadsOfHIV2() throws IOException {
		hiv2.assertReads("sequence-reads-analysis.json", "HIV2A", List.of(
			reads("PR", 54, Map.of("ATA", 900, "ATG", 100)),
			reads("RT", 88, Map.of("TAG", 30, "ACA", 970)),
			reads("RT", 184, Map.of("ATG", 500, "GTG", 500)),
			reads("IN", 148, Map.of("CAA", 600, "CAT", 400))));
	}

	@Test
	public void testAllFieldsOfMutationsOfHIV2() throws IOException {
		hiv2.assertMutations("mutations-analysis.json", List.of("PR:I54M", "RT:K65R", "RT:Q151M", "IN:Q148H"));
	}

	@Test
	public void testAllFieldsOfGeneOfHIV2() throws IOException {
		hiv2.assertGene("gene.json", "IN");
	}

}
