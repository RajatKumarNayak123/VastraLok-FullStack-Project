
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

    // Common Google Apps Script email sender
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

    // Flexible plain-text email method
    public void sendEmail(String toEmail, String subject, String body) {
        sendViaAppsScript(toEmail, subject, body, body);
    }

    // Professionally formatted OTP email
    public void sendOtpEmail(String toEmail, String otp, String purpose) {

        String subject = "Your OTP Code for VastraLok Verification";

        String body = "Your OTP for " + purpose + " is: " + otp
                + "\n\nIt will expire in 5 minutes.\n\n"
                + "If you did not request this code, please ignore this email.";

        String html = """
            <html>
            <body style="margin:0;padding:0;background:#f4f6f8;font-family:Arial,sans-serif;">

              <div style="max-width:600px;margin:30px auto;background:#ffffff;
                          border-radius:10px;overflow:hidden;
                          box-shadow:0 3px 12px rgba(0,0,0,0.08);">

                <div style="background:#139277;padding:25px;text-align:center;">
                  <h1 style="margin:0;color:#ffffff;font-size:28px;">
                    VastraLok
                  </h1>
                  <p style="margin:8px 0 0;color:#e8fff8;font-size:14px;">
                    Fashion Delivered with Care
                  </p>
                </div>

                <div style="padding:30px 25px;text-align:center;">

                  <h2 style="color:#222;margin-top:0;">
                    Verify Your Account
                  </h2>

                  <p style="color:#555;font-size:15px;line-height:1.6;">
                    You requested verification for
                    <b>%s</b>.
                    Please use the OTP below to continue.
                  </p>

                  <div style="background:#f0f8f5;border:1px dashed #139277;
                              border-radius:8px;padding:20px;margin:25px 0;">

                    <p style="margin:0 0 10px;color:#555;font-size:13px;">
                      YOUR VERIFICATION CODE
                    </p>

                    <h1 style="margin:0;color:#139277;
                               font-size:34px;letter-spacing:8px;">
                      %s
                    </h1>

                  </div>

                  <p style="color:#d97706;font-size:14px;font-weight:bold;">
                    This OTP expires in 5 minutes.
                  </p>

                  <p style="color:#777;font-size:13px;line-height:1.6;">
                    For your security, never share this OTP with anyone.
                    If you did not request this code, please ignore this email.
                  </p>

                </div>

                <div style="background:#f7f7f7;padding:18px;text-align:center;">
                  <p style="margin:0;color:#888;font-size:12px;">
                    Thank you for choosing VastraLok ❤️
                  </p>
                  <p style="margin:6px 0 0;color:#888;font-size:12px;">
                    © VastraLok Team
                  </p>
                </div>

              </div>

            </body>
            </html>
            """.formatted(purpose, otp);

        sendViaAppsScript(toEmail, subject, body, html);
    }

    // Original Order Confirmation Invoice Design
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
                    itemRows.toString(),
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
