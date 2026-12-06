package com.ecommerce.order.client;

import com.ecommerce.order.dto.response.ProductResponse;
import com.ecommerce.order.exception.ProductServiceException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class ProductClient {
    private final RestClient restClient;

    public ProductClient(
            @Qualifier("productRestClient") RestClient restClient
    ) {
        this.restClient = restClient;
    }

    public ProductResponse getProductById(Long productId) {

        try {

            return restClient
                    .get()
                    .uri("/api/products/{id}", productId)
                    .retrieve()
                    .body(ProductResponse.class);

        } catch (RestClientResponseException ex) {
            throw new ProductServiceException("Product Service returned HTTP status: " + ex.getStatusCode().value(), ex);
        } catch (ResourceAccessException ex) {
            throw new ProductServiceException("Unable to communicate with Product Service", ex);
        }
    }
}
