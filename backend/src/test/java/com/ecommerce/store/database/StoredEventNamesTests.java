package com.ecommerce.store.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import com.ecommerce.store.IntegrationTest;

/** An event stored before the classes moved finds its listener again. */
@IntegrationTest
class StoredEventNamesTests {

	@Autowired
	private JdbcClient jdbc;

	/** A listener as the event registry stores it: class.method(event). */
	private record Stored(String listener, String event) {

		Stored beforeTheMove() {
			return new Stored(old(listener), old(event));
		}

		private static String old(String name) {
			return name.replace("service.event.", "service.").replace("impl.notification.", "impl.").replace("impl.fulfilment.", "impl.");
		}

	}

	@Test
	@Transactional
	void waitingEventsAreRenamed() throws IOException {
		List<Stored> now = new ArrayList<>();
		for (JavaClass type : new ClassFileImporter().importPackages("com.ecommerce.store.service.impl")) {
			for (JavaMethod method : type.getMethods()) {
				if (method.isAnnotatedWith(TransactionalEventListener.class)) {
					String event = method.getRawParameterTypes().getFirst().getName();
					now.add(new Stored(type.getName() + "." + method.getName() + "(" + event + ")", event));
				}
			}
		}
		assertThat(now).hasSize(8).allSatisfy(stored -> assertThat(stored.beforeTheMove()).isNotEqualTo(stored));

		List<UUID> ids = now.stream().map(stored -> insert(stored.beforeTheMove())).toList();
		String migration = new ClassPathResource("db/migration/V23__event_names.sql").getContentAsString(StandardCharsets.UTF_8);
		jdbc.sql(migration).update();
		assertThat(ids.stream().map(this::read)).containsExactlyElementsOf(now);

		jdbc.sql(migration).update();
		assertThat(ids.stream().map(this::read)).as("a second run changes nothing").containsExactlyElementsOf(now);
	}

	private UUID insert(Stored stored) {
		UUID id = UUID.randomUUID();
		jdbc.sql("""
				insert into event_publication (id, listener_id, event_type, serialized_event, publication_date)
				values (?, ?, ?, '{}', now())""").params(id, stored.listener(), stored.event()).update();
		return id;
	}

	private Stored read(UUID id) {
		return jdbc.sql("select listener_id as listener, event_type as event from event_publication where id = ?")
			.params(id)
			.query(Stored.class)
			.single();
	}

}
