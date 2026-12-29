package edu.stanford.hivdb.mutations;

import static org.junit.Assert.assertEquals;

import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;

import edu.stanford.hivdb.hivfacts.HIV;


public class MultiCodonsMutationTest {

	private final static HIV hiv = HIV.getInstance();

	private static final String DEL = "---";
	private static final String ALA = "GCC";
	private static final String ALA_INS = "GCCGGG";

	/** Text of RT position 70 (K), with the reads evenly split over the codons */
	private static String textOf(String... codons) {
		Map<String, Long> allCodonReads = new TreeMap<>();
		for (String codon : codons) {
			allCodonReads.put(codon, 100L);
		}
		PositionCodonReads<HIV> reads = new PositionCodonReads<>(
			hiv.getGene("HIV1RT"), 70, 100L * codons.length, allCodonReads);
		return MultiCodonsMutation.fromPositionCodonReads(reads, 0.1, 1).getHumanFormat();
	}

	@Test
	public void testPureIndelsHaveNoSlash() {
		assertEquals("K70del", textOf(DEL));
		assertEquals("K70ins", textOf(ALA_INS));
		assertEquals("K70ins/del", textOf(DEL, ALA_INS));
	}

	@Test
	public void testMixturesWithIndelsKeepSlash() {
		assertEquals("K70A/del", textOf(ALA, DEL));
		assertEquals("K70A/ins", textOf(ALA, ALA_INS));
		assertEquals("K70A/ins/del", textOf(ALA, ALA_INS, DEL));
	}

}
