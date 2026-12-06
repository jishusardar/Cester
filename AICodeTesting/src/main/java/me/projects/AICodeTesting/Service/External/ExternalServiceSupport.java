package me.projects.AICodeTesting.Service.External;

import me.projects.AICodeTesting.Exception.ExternalServiceException;
import me.projects.AICodeTesting.Exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.function.Supplier;

/**
 * Shared wrapper for executing downstream {@link org.springframework.web.client.RestClient} calls
 * and translating HTTP/transport failures into domain exceptions.
 */
final class ExternalServiceSupport {

    private ExternalServiceSupport() {
    }

    static <T> T execute(String serviceName, String notFoundMessage, Supplier<T> action) {
        try {
            return action.get();
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException(notFoundMessage);
        } catch (RestClientResponseException ex) {
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
            throw new ExternalServiceException(
                    serviceName,
                    status != null ? status : HttpStatus.BAD_GATEWAY,
                    serviceName + " service returned HTTP " + ex.getStatusCode().value(),
                    ex);
        } catch (RestClientException ex) {
            throw new ExternalServiceException(
                    serviceName,
                    HttpStatus.BAD_GATEWAY,
                    "Failed to communicate with " + serviceName + " service",
                    ex);
        }
    }
}
