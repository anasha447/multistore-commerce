package com.ecommerce.store.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every JSON answer the contract names is checked with {@link Shape#assertShape} by some test. Answers without
 * a body (void) and the image bytes are proven by status and content type where they are tested.
 */
class ShapeCoverageTests {

	private static final Pattern CHECKED = Pattern.compile("assertShape\\([^;]*?\"([^\"]+)\"\\)", Pattern.DOTALL);

	private static final Set<String> NOT_JSON = Set.of("void", "ResponseEntity<byte[]>");

	@Test
	void everyAnswerOfTheContractHasItsShapeChecked() throws IOException {
		Set<String> checked = new TreeSet<>();
		try (Stream<Path> files = Files.walk(Path.of("src/test/java"))) {
			for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				Matcher found = CHECKED.matcher(Files.readString(file));
				while (found.find()) {
					checked.add(found.group(1));
				}
			}
		}
		TreeMap<String, Set<String>> unchecked = new TreeMap<>();
		for (Contract.Endpoint endpoint : Contract.load().endpoints()) {
			if (!NOT_JSON.contains(endpoint.returns()) && !checked.contains(endpoint.returns())) {
				unchecked.computeIfAbsent(endpoint.returns(), type -> new TreeSet<>()).add(endpoint.key());
			}
		}
		assertThat(unchecked).as("answers no test checks").isEmpty();
	}

}
