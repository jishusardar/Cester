package me.projects.AICodeTesting.Service.Testing;

import lombok.RequiredArgsConstructor;
import me.projects.AICodeTesting.Entity.PublicEndpointLimit;
import me.projects.AICodeTesting.Models.Status;
import me.projects.AICodeTesting.Repository.PublicEndpointLimitRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class PublicEndpointService {
    private PublicEndpointLimitRepository publicEndpointLimitRepository;
    private int limit;

    public PublicEndpointService(PublicEndpointLimitRepository publicEndpointLimitRepository,@Value("${spring.public.endpoint.limit}") int limit) {
        this.publicEndpointLimitRepository = publicEndpointLimitRepository;
        this.limit = limit;
    }

    public boolean check(String ip_Address, String endpoint){
        Optional<PublicEndpointLimit> endpointLimit=publicEndpointLimitRepository.findByIpAddressAndEndpoint(ip_Address, endpoint);
        if(endpointLimit.isEmpty()){
            PublicEndpointLimit publicEndpointLimit=new PublicEndpointLimit();
            publicEndpointLimit.setEndpoint(endpoint);
            publicEndpointLimit.setIpAddress(ip_Address);
            publicEndpointLimit.setHeadcount(1);
            publicEndpointLimit.setStatus(Status.OPEN);
            publicEndpointLimitRepository.save(publicEndpointLimit);
            return true;
        }
        PublicEndpointLimit EndpointLimit=endpointLimit.get();
        int headcount=EndpointLimit.getHeadcount();
        EndpointLimit.setHeadcount(headcount+1);
        if(EndpointLimit.getHeadcount()>limit){
            EndpointLimit.setStatus(Status.RESTRICTED);
            publicEndpointLimitRepository.save(EndpointLimit);
            return false;
        }
        publicEndpointLimitRepository.save(EndpointLimit);
        return true;
    }
}
