package com.neelkanthgym.crm.person;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PersonRepository extends JpaRepository<Person, UUID>, JpaSpecificationExecutor<Person> {

    Optional<Person> findByPhone(String phone);

    java.util.List<Person> findAllByPhoneIn(java.util.Collection<String> phones);

    boolean existsByPhoneAndIdNot(String phone, UUID id);
}
