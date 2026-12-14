
package com.shopzone.service;

import com.shopzone.entity.Order;
import com.shopzone.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderEmailAsyncService {

    private final OrderRepository orderRepository;
    private final EmailService emailService;

    @Async
    @Transactional(readOnly = true)
    public void sendOrderInvoiceEmail(Long orderId) {
        try {
            Order order = orderRepository.findOrderWithDetails(orderId)
                    .orElseThrow(() ->
                            new RuntimeException("Order not found: " + orderId));

            emailService.sendOrderInvoiceEmail(order);

            log.info("Background invoice email processing completed for order {}",
                    orderId);

        } catch (Exception e) {
            log.error("Background invoice email failed for order {}",
                    orderId, e);
        }
    }
}
