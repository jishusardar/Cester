package me.projects.AICodeTesting.Service.Testing;

import me.projects.AICodeTesting.Entity.PublicEndpointLimit;
import me.projects.AICodeTesting.Exception.ValidationSupport;
import me.projects.AICodeTesting.Models.Status;
import me.projects.AICodeTesting.Repository.PublicEndpointLimitRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class PublicEndpointService {
    private final PublicEndpointLimitRepository publicEndpointLimitRepository;
    private final int limit;

    public PublicEndpointService(
            PublicEndpointLimitRepository publicEndpointLimitRepository,
            @Value("${spring.public.endpoint.limit}") int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("spring.public.endpoint.limit must be positive");
        }
        this.publicEndpointLimitRepository = publicEndpointLimitRepository;
        this.limit = limit;
    }

    public boolean check(String ip_Address, String endpoint) {
        ValidationSupport.requireNonBlank(ip_Address, "ipAddress");
        ValidationSupport.requireNonBlank(endpoint, "endpoint");
        Optional<PublicEndpointLimit> endpointLimit = publicEndpointLimitRepository.findByIpAddressAndEndpoint(ip_Address, endpoint);
        if (endpointLimit.isEmpty()) {
            PublicEndpointLimit publicEndpointLimit = new PublicEndpointLimit();
            publicEndpointLimit.setEndpoint(endpoint);
            publicEndpointLimit.setIpAddress(ip_Address);
            publicEndpointLimit.setHeadcount(1);
            publicEndpointLimit.setStatus(Status.OPEN);
            publicEndpointLimitRepository.save(publicEndpointLimit);
            return true;
        }
        PublicEndpointLimit existingLimit = endpointLimit.get();
        int headcount = existingLimit.getHeadcount();
        existingLimit.setHeadcount(headcount + 1);
        if (existingLimit.getHeadcount() > limit) {
            existingLimit.setStatus(Status.RESTRICTED);
            publicEndpointLimitRepository.save(existingLimit);
            return false;
        }
        publicEndpointLimitRepository.save(existingLimit);
        return true;
    }
}
