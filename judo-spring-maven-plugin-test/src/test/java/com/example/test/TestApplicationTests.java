package com.example.test;

import hu.blackbelt.judo.api.test.test.person.Person;
import hu.blackbelt.judo.api.test.test.person.PersonDao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class TestApplicationTests {

	@Autowired
	PersonDao personDao;

	@Test
	void testDaoFunctions() {
		Person createdPerson = personDao.create(Person.builder()
				.withFirstName("FirstName")
				.withLastName("LastName")
				.build());

		assertEquals(Optional.of("FirstName"), createdPerson.getFirstName());
		assertEquals(Optional.of("LastName"), createdPerson.getLastName());
		// Test derived
		assertEquals(Optional.of("FirstName LastName"), createdPerson.getFullName());
	}

}
