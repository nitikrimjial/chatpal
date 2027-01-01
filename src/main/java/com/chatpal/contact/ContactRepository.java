package com.chatpal.contact;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ContactRepository extends JpaRepository<Contact, ContactId> {

    @Query("select c from Contact c join fetch c.person p where c.id.ownerId = :ownerId order by p.username")
    List<Contact> findAllOf(long ownerId);

    @Query("select count(c) from Contact c where c.id.ownerId = :ownerId")
    long countOf(long ownerId);
}
