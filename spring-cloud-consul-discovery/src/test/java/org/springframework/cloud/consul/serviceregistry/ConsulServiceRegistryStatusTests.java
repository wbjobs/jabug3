/*
 * Copyright 2013-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.cloud.consul.serviceregistry;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.cloud.consul.ConsulClient;
import org.springframework.cloud.consul.model.http.agent.NewService;
import org.springframework.cloud.consul.model.http.health.Check;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.boot.health.contributor.Status.OUT_OF_SERVICE;
import static org.springframework.boot.health.contributor.Status.UNKNOWN;
import static org.springframework.boot.health.contributor.Status.UP;

/**
 * Unit tests for {@link ConsulServiceRegistry#getStatus(ConsulRegistration)}.
 */
@ExtendWith(MockitoExtension.class)
class ConsulServiceRegistryStatusTests {

	private static final String SERVICE_ID = "myService";

	private static final String INSTANCE_ID = "myService-1";

	@Mock
	private ConsulClient client;

	private ConsulServiceRegistry serviceRegistry;

	@BeforeEach
	void setUp() {
		this.serviceRegistry = new ConsulServiceRegistry(this.client, null, null, null);
	}

	@Test
	void nullBodyReturnsUnknown() {
		stubChecks(null);
		assertThat(this.serviceRegistry.getStatus(registration())).isEqualTo(UNKNOWN.getCode());
	}

	@Test
	void emptyChecksReturnUnknown() {
		stubChecks(List.of());
		assertThat(this.serviceRegistry.getStatus(registration())).isEqualTo(UNKNOWN.getCode());
	}

	@Test
	void noMatchingCheckReturnsUnknown() {
		stubChecks(List.of(check("anotherService-9", "Service Check")));
		assertThat(this.serviceRegistry.getStatus(registration())).isEqualTo(UNKNOWN.getCode());
	}

	@Test
	void checkWithNullServiceIdDoesNotThrowAndReturnsUnknown() {
		// A node level check (for example serfHealth) has no service id.
		stubChecks(List.of(check(null, "serfHealth")));
		assertThat(this.serviceRegistry.getStatus(registration())).isEqualTo(UNKNOWN.getCode());
	}

	@Test
	void matchingCheckReturnsUp() {
		stubChecks(List.of(check(INSTANCE_ID, "Service Check")));
		assertThat(this.serviceRegistry.getStatus(registration())).isEqualTo(UP.getCode());
	}

	@Test
	void maintenanceCheckReturnsOutOfService() {
		stubChecks(List.of(check(INSTANCE_ID, "Service Maintenance Mode")));
		assertThat(this.serviceRegistry.getStatus(registration())).isEqualTo(OUT_OF_SERVICE.getCode());
	}

	@Test
	void maintenanceCheckAmongOthersReturnsOutOfService() {
		stubChecks(List.of(check(INSTANCE_ID, "Service Check"), check(INSTANCE_ID, "Service Maintenance Mode")));
		assertThat(this.serviceRegistry.getStatus(registration())).isEqualTo(OUT_OF_SERVICE.getCode());
	}

	private void stubChecks(List<Check> checks) {
		when(this.client.getHealthChecksForService(SERVICE_ID))
			.thenReturn(new ResponseEntity<>(checks, HttpStatus.OK));
	}

	private ConsulRegistration registration() {
		NewService service = new NewService();
		service.setName(SERVICE_ID);
		service.setId(INSTANCE_ID);
		return new ConsulRegistration(service, null);
	}

	private Check check(String serviceId, String name) {
		Check check = new Check();
		check.setServiceId(serviceId);
		check.setName(name);
		return check;
	}

}
