package com.claudeduet.llm;

import java.util.List;
import java.util.function.Function;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Checks a model answer in three steps: JSON, schema, business rules. A failed step ends the check. */
public class OutputValidator<T> {

	public enum Step {

		JSON, SCHEMA, RULES

	}

	/** {@code failedAt} is null and {@code value} is set only when every step passed. */
	public record Result<T>(Step failedAt, List<String> errors, T value) {

		public boolean valid() {
			return failedAt == null;
		}

	}

	private final Schema schema;

	private final Class<T> type;

	public OutputValidator(JsonNode schema, Class<T> type) {
		this.schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schema);
		this.type = type;
	}

	/** {@code rules} returns the errors of an answer that already follows the schema. */
	public Result<T> validate(String output, Function<T, List<String>> rules) {
		JsonNode json;
		try {
			json = JsonMapper.shared().readTree(output);
		}
		catch (JacksonException ex) {
			return new Result<>(Step.JSON, List.of("The answer is not one valid JSON object"), null);
		}
		List<String> errors = schema.validate(json).stream().map(Object::toString).toList();
		if (!errors.isEmpty()) {
			return new Result<>(Step.SCHEMA, errors, null);
		}
		T value;
		try {
			value = JsonMapper.shared().treeToValue(json, type);
		}
		catch (JacksonException ex) {
			// For example a number that follows the schema but is too large.
			return new Result<>(Step.SCHEMA, List.of("A value is outside the range the program can read"), null);
		}
		errors = rules.apply(value);
		return errors.isEmpty() ? new Result<>(null, List.of(), value) : new Result<>(Step.RULES, errors, null);
	}

}
