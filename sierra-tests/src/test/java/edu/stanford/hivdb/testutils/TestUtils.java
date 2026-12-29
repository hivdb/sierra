package edu.stanford.hivdb.testutils;

import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.commons.io.IOUtils;

import edu.stanford.hivdb.utilities.Json;

public class TestUtils {
	
	public static String TEST_RESULT_FOLDER = "testResult/"; 


	public static void writeFile(String filePath, String output) {
	
		filePath = TEST_RESULT_FOLDER + filePath;
		Path path = Path.of(filePath);
		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, output);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
	
	public static FileOutputStream getFileOutputStream(String filePath) throws FileNotFoundException {
		filePath = TEST_RESULT_FOLDER + filePath;
		
		return new FileOutputStream(filePath);
	}

	public static String readTestResourceToString(String resPath) throws IOException {
		InputStream stream = readTestResource(resPath);
		return IOUtils.toString(stream, StandardCharsets.UTF_8);
	}
	
	public static InputStream readTestResource(String filePath) throws FileNotFoundException {
		InputStream input = (
				TestUtils.class.getClassLoader()
				.getResourceAsStream(filePath));
		
		return input;
	}

	public static void writeTSVFile(String filePath, String[] header, List<List<String>> rows) {
		StringBuilder fileContent = new StringBuilder();
		String headerLine = String.join("\t", header);
		
		fileContent.append(headerLine);
		fileContent.append("\n");
		
		
		for (List<String> row: rows) {
			fileContent.append(
					String.join("\t", row)
					);
			fileContent.append("\n");
		}

		writeFile(filePath, fileContent.toString());
		
		return;
	}
	
	public static void writeJSONFile(String filePath, Object object) {
		writeFile(filePath, Json.dumps(object));
		return;
	}
	
	public static boolean isTravisBuild() {
		return System.getenv().getOrDefault("TRAVIS", "false").equals("true");
	}
}