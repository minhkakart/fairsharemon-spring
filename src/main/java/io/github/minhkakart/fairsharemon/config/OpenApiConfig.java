package io.github.minhkakart.fairsharemon.config;

import java.util.List;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.PathParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * springdoc builds the document from controller signatures. It can't see what
 * ApiResponseWrapper does at runtime, so this customizer rewrites the document to match the wire:
 * every 2xx body inside the envelope, the error envelope for 400 and 404, and the {version} path
 * variable declared as a parameter.
 */
@Configuration
public class OpenApiConfig {

	private static final String API_ERROR = "ApiError";

	@Bean
	OpenAPI fairShareMonOpenApi() {
		return new OpenAPI().info(new Info()
				.title("FairShareMon API")
				.version("1")
				.description("Every response is {data, isSuccess, error}. See docs/lessons/08-one-envelope.md."));
	}

	@Bean
	OpenApiCustomizer envelopeCustomizer() {
		return openApi -> {
			openApi.getComponents().addSchemas(API_ERROR, new ObjectSchema()
					.addProperty("code", new IntegerSchema().example(3000))
					.addProperty("message", new StringSchema().example("Member not found."))
					.addProperty("fields", new MapSchema()
							.additionalProperties(new ArraySchema().items(new StringSchema()))
							.description("Only for validation errors (code 1001): field path to messages")));

			openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
				wrapSuccessBodies(operation.getResponses());
				operation.getResponses().addApiResponse("400", error("Invalid request (code 1001)"));
				if (path.contains("{uuid}")) {
					operation.getResponses().addApiResponse("404", error("Not found, or not yours"));
				}
				if (path.contains("{version}")) {
					declareVersion(operation);
				}
			}));
		};
	}

	private static void wrapSuccessBodies(ApiResponses responses) {
		responses.forEach((status, response) -> {
			if (status.startsWith("2") && response.getContent() != null) {
				response.getContent().values().forEach(media -> media.setSchema(envelope(media.getSchema())));
			}
		});
	}

	private static Schema<?> envelope(Schema<?> data) {
		return new ObjectSchema()
				.addProperty("data", data)
				.addProperty("isSuccess", new BooleanSchema().example(true))
				.addProperty("error", new Schema<>().$ref("#/components/schemas/" + API_ERROR)
						.description("null when isSuccess is true"));
	}

	private static ApiResponse error(String description) {
		Schema<?> body = new ObjectSchema()
				.addProperty("data", new ObjectSchema().description("always null"))
				.addProperty("isSuccess", new BooleanSchema().example(false))
				.addProperty("error", new Schema<>().$ref("#/components/schemas/" + API_ERROR));
		return new ApiResponse().description(description)
				.content(new Content().addMediaType("application/json", new MediaType().schema(body)));
	}

	private static void declareVersion(Operation operation) {
		boolean declared = operation.getParameters() != null
				&& operation.getParameters().stream().anyMatch(p -> "version".equals(p.getName()));
		if (!declared) {
			operation.addParametersItem(new PathParameter()
					.name("version")
					.description("API version. Only 1 exists.")
					.schema(new StringSchema()._enum(List.of("1"))._default("1")));
		}
	}

}
