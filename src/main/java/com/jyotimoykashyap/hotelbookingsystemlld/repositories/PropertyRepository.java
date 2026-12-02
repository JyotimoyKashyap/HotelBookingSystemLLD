package com.jyotimoykashyap.hotelbookingsystemlld.repositories;

import com.jyotimoykashyap.hotelbookingsystemlld.entities.Property;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PropertyRepository extends JpaRepository<Property, String>, JpaSpecificationExecutor<Property> {

    List<Property> findByOwnerId(String ownerId);

    @Query("""
            SELECT DISTINCT p FROM Property p
            WHERE LOWER(p.address.city) = LOWER(:query)
               OR LOWER(p.address.locality) = LOWER(:query)
            """)
    List<Property> findByCityOrLocalityIgnoreCase(@Param("query") String query);
}
