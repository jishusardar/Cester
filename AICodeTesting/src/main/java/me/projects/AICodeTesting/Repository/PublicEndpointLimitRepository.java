package me.projects.AICodeTesting.Repository;

import me.projects.AICodeTesting.Entity.PublicEndpointLimit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PublicEndpointLimitRepository extends JpaRepository<PublicEndpointLimit,Long> {
    Optional<PublicEndpointLimit> findByIpAddressAndEndpoint(String ipAddress, String endpoint);
}
