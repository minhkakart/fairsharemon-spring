package io.github.minhkakart.fairsharemon.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * The version is the second path segment of /api/... URLs: /api/v1/members is version 1.
 *
 * Not done with spring.mvc.apiversion.use.path-segment=1: that reads segment 1 of every request
 * path, so /lesson07/money was rejected as "Invalid API version: 'money'". The predicate limits
 * versioning to /api/, and other paths simply have no version.
 */
@Configuration
public class ApiVersionConfig implements WebMvcConfigurer {

	@Override
	public void configureApiVersioning(ApiVersionConfigurer configurer) {
		configurer
				.usePathSegment(1, path -> path.pathWithinApplication().value().startsWith("/api/"))
				.setVersionRequired(false)
				.addSupportedVersions("1");
	}

}
