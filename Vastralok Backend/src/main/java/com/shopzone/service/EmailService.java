
package com.shopzone.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopzone.entity.Order;
import com.shopzone.entity.OrderItem;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
public class EmailService {

    @Value("${APPS_SCRIPT_URL}")
    private String appsScriptUrl;

    @Value("${API_SECRET}")
    private String apiSecret;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public EmailService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    private void sendViaAppsScript(
            String toEmail,
            String subject,
            String body,
            String htmlBody
    ) {
        try {
            Map<String, String> payload = new LinkedHashMap<>();
            payload.put("secret", apiSecret);
            payload.put("to", toEmail);
            payload.put("subject", subject);
            payload.put("body", body);
            payload.put("htmlBody", htmlBody);

            String json = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(appsScriptUrl))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode result = objectMapper.readTree(response.body());

            if (!result.path("success").asBoolean(false)) {
                throw new IllegalStateException(
                        "Email service failed: "
                                + result.path("message").asText("Unknown error")
                );
            }

            log.info("Email successfully sent to {}", toEmail);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Email request interrupted", e);

        } catch (Exception e) {
            log.error("Email sending failed for {}", toEmail, e);
            throw new IllegalStateException("Unable to send email", e);
        }
    }

    public void sendEmail(String toEmail, String subject, String body) {
        sendViaAppsScript(toEmail, subject, body, body);
    }

    public void sendOtpEmail(String toEmail, String otp, String purpose) {
        String subject = "Your OTP Code for verification";

        String body = "Your OTP for " + purpose + " is: " + otp
                + "\n\nIt will expire in 5 minutes.";

        sendEmail(toEmail, subject, body);
    }

    public void sendOrderInvoiceEmail(Order order) {

        if (order == null || order.getEmail() == null) {
            log.error("Order or email missing. Invoice not sent.");
            return;
        }

        try {
            DateTimeFormatter formatter =
                    DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

            String orderDate = order.getOrderDate().format(formatter);

            StringBuilder itemRows = new StringBuilder();
            double grandTotal = 0;

            for (OrderItem item : order.getItems()) {
                double lineTotal = item.getPrice() * item.getQuantity();
                grandTotal += lineTotal;

                itemRows.append("""
                    <tr>
                      <td style="border:1px solid #ddd;padding:8px;">
                        <img src="%s" width="60"/>
                      </td>
                      <td style="border:1px solid #ddd;padding:8px;">%s</td>
                      <td style="border:1px solid #ddd;padding:8px;">%d</td>
                      <td style="border:1px solid #ddd;padding:8px;">₹%.2f</td>
                      <td style="border:1px solid #ddd;padding:8px;">₹%.2f</td>
                    </tr>
                    """.formatted(
                        item.getProduct().getImgUrl(),
                        item.getProduct().getName(),
                        item.getQuantity(),
                        item.getPrice(),
                        lineTotal
                ));
            }

            String html = """
                <div style="font-family:Arial;max-width:700px;margin:auto">
                  <h2 style="color:#2e7d32;">✅ Order Confirmed</h2>

                  <p>Hi <b>%s</b>,<br/>
                  Thank you for shopping with <b>VastraLok ❤️</b></p>

                  <hr/>

                  <p>
                    <b>Order ID:</b> %d <br/>
                    <b>Order Date:</b> %s <br/>
                    <b>Payment Status:</b> PAID
                  </p>

                  <h3>🛒 Order Items</h3>
                  <table width="100%%" style="border-collapse:collapse">
                    <tr style="background:#f5f5f5">
                      <th>Image</th>
                      <th>Product</th>
                      <th>Qty</th>
                      <th>Price</th>
                      <th>Total</th>
                    </tr>
                    %s
                  </table>

                  <h3 style="margin-top:15px;">📍 Delivery Address</h3>
                  <p>
                    %s<br/>
                    📞 %s<br/>
                    %s, %s<br/>
                    %s, %s - %s
                  </p>

                  <h2>💰 Grand Total: ₹%.2f</h2>

                  <hr/>
                  <p>We’ll notify you once your order is shipped 🚚</p>
                  <p><b>VastraLok Team</b></p>
                </div>
                """.formatted(
                    order.getName(),
                    order.getId(),
                    orderDate,
                    itemRows,
                    order.getName(),
                    order.getPhone(),
                    order.getStreet(),
                    order.getTown(),
                    order.getDist(),
                    order.getState(),
                    order.getPincode(),
                    grandTotal
            );

            sendViaAppsScript(
                    order.getEmail(),
                    "🛍 Order Confirmed | VastraLok",
                    "Your VastraLok order has been confirmed.",
                    html
            );

            log.info("Invoice email sent for Order ID {}", order.getId());

        } catch (Exception e) {
            log.error("Invoice email failed for Order ID {}", order.getId(), e);
        }
    }
}
