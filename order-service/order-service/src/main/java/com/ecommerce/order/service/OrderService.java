package com.ecommerce.order.service;

import com.ecommerce.order.client.ProductClient;
import com.ecommerce.order.dto.request.OrderItemRequest;
import com.ecommerce.order.dto.request.OrderRequest;
import com.ecommerce.order.dto.response.OrderItemResponse;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.dto.response.PageResponse;
import com.ecommerce.order.dto.response.ProductResponse;
import com.ecommerce.order.enums.OrderStatus;
import com.ecommerce.order.exception.InvalidOrderStatusException;
import com.ecommerce.order.exception.OrderNotFoundException;
import com.ecommerce.order.exception.ProductServiceException;
import com.ecommerce.order.model.Order;
import com.ecommerce.order.model.OrderItem;
import com.ecommerce.order.repository.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductClient productClient;

    public OrderService(OrderRepository orderRepository,ProductClient productClient){
        this.orderRepository = orderRepository;
        this.productClient = productClient;
    }

    // Create order
    @Transactional
    public OrderResponse createOrder(Long customerId,OrderRequest request){
        Order order = new Order();
        order.setCustomerId(customerId);
        BigDecimal totalAmount = BigDecimal.ZERO;

        for(OrderItemRequest itemRequest: request.getItems()){

            ProductResponse product = productClient.getProductById(itemRequest.getProductId());

            validateProduct(product);
            OrderItem orderItem = new OrderItem();
            orderItem.setProductId(product.getId());
            orderItem.setProductName(product.getName());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(itemRequest.getQuantity());

            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(itemRequest.getQuantity()));

            totalAmount = totalAmount.add(subtotal);

            order.addItem(orderItem);
        }
        order.setTotalAmount(totalAmount);

        Order savedOrder = orderRepository.save(order);

        return mapToResponse(savedOrder);
    }



    // Get order by id
    @Transactional(readOnly = true)

    public OrderResponse getOrderbyId(Long orderId,Long customerId){
        Order order = orderRepository
                .findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found with ID: " + orderId
                        )
                );
        return mapToResponse(order);
    }

    // Get my orders
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getMyOrders(Long customerId, OrderStatus status, Pageable pageable) {
        Page<Order> orderPage;

        if (status == null) {
            orderPage = orderRepository.findAllByCustomerId(customerId, pageable);
        } else {
            orderPage = orderRepository.findAllByCustomerIdAndStatus(customerId, status, pageable);
        }

        Page<OrderResponse> responsePage = orderPage.map(this::mapToResponse);

        return new PageResponse<>(
                responsePage.getContent(),
                responsePage.getNumber(),
                responsePage.getSize(),
                responsePage.getTotalElements(),
                responsePage.getTotalPages(),
                responsePage.isLast()
        );
    }

    // Confirm order
    @Transactional
    public OrderResponse confirmOrder(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found with ID: " + orderId
                        )
                );

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new InvalidOrderStatusException(
                    "Only pending orders can be confirmed"
            );
        }

        order.setStatus(OrderStatus.CONFIRMED);

        return mapToResponse(order);
    }

    // Complete order
    @Transactional
    public OrderResponse completeOrder(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found with ID: " + orderId
                        )
                );

        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new InvalidOrderStatusException(
                    "Only confirmed orders can be completed"
            );
        }

        order.setStatus(OrderStatus.COMPLETED);

        return mapToResponse(order);
    }

    // Cancel order
    @Transactional
    public OrderResponse cancelOrder(Long orderId, Long customerId) {
        Order order = orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found with ID: " + orderId
                        )
                );

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidOrderStatusException(
                    "Order is already cancelled"
            );
        }

        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new InvalidOrderStatusException(
                    "Completed orders cannot be cancelled"
            );
        }

        order.setStatus(OrderStatus.CANCELLED);

        return mapToResponse(order);
    }

    // Validation
    private void validateProduct(ProductResponse product) {

        if (product == null) {
            throw new ProductServiceException("Product information could not be retrieved");
        }

        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new ProductServiceException("Product is not available for purchase");
        }

        if (product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ProductServiceException("Product has an invalid price");
        }
    }

    // Response
    private OrderResponse mapToResponse(Order order) {

        List<OrderItemResponse> items = order.getItems()
                .stream()
                .map(item -> new OrderItemResponse(
                        item.getId(),
                        item.getProductId(),
                        item.getProductName(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getSubtotal()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getCustomerId(),
                items,
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}
