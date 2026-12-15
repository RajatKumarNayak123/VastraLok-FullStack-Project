package com.shopzone.controller;

import com.shopzone.dto.*;
import com.shopzone.entity.User;
import com.shopzone.service.UserService;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.Principal;
import org.springframework.beans.factory.annotation.Value;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/auth")
public class UserController {

    @Autowired
    private UserService userService;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;
    // Register
    @PostMapping("/signup")
    public ResponseEntity<User> registerUser(@RequestBody UserRegistrationDto userDto) {
        User savedUser = userService.registerUser(userDto);
        return ResponseEntity.ok(savedUser);
    }

    // Profile
    @GetMapping("/profile")
    public User getUserProfile(Principal principal) {
        return userService.findByEmail(principal.getName());
    }

    // Update profile
    @PutMapping("/update-profile")
    public ResponseEntity<?> updateProfile(@RequestBody User userDetails, Principal principal) {
        try {
            if (principal == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
            }

            User user = userService.findByEmail(principal.getName());

            user.setName(userDetails.getName());
            user.setEmail(userDetails.getEmail());
            user.setPhone(userDetails.getPhone());
            user.setGender(userDetails.getGender());

            userService.save(user);

            return ResponseEntity.ok(user);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Failed to update profile");
        }
    }

    
    // Upload profile picture
    @PostMapping("/upload-profile-pic")
    public ResponseEntity<String> uploadPhoto(
            @RequestParam("file") MultipartFile file,
            Principal principal) throws IOException {

        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not authenticated");
        }

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("Please select an image");
        }

        String contentType = file.getContentType();

        if (contentType == null || !contentType.startsWith("image/")) {
            return ResponseEntity.badRequest().body("Only image files are allowed");
        }

        Path profileDir = Paths.get(uploadDir, "profile-pics")
                .toAbsolutePath()
                .normalize();

        Files.createDirectories(profileDir);

        String originalName = file.getOriginalFilename();
        String extension = "";

        if (originalName != null && originalName.lastIndexOf('.') >= 0) {
            extension = originalName.substring(originalName.lastIndexOf('.'));
        }

        String fileName = UUID.randomUUID() + extension;

        Path filePath = profileDir.resolve(fileName).normalize();

        if (!filePath.startsWith(profileDir)) {
            return ResponseEntity.badRequest().body("Invalid file name");
        }

        User user = userService.findByEmail(principal.getName());

        // Remove previous picture from the same persistent directory
        String oldImage = user.getProfileImage();

        if (oldImage != null && !oldImage.isBlank()
                && !oldImage.startsWith("http")) {
            Path oldPath = profileDir.resolve(oldImage).normalize();

            if (oldPath.startsWith(profileDir)) {
                Files.deleteIfExists(oldPath);
            }
        }

        Files.copy(file.getInputStream(), filePath,
                StandardCopyOption.REPLACE_EXISTING);

        user.setProfileImage(fileName);
        userService.save(user);

        return ResponseEntity.ok(fileName);
    }

    // Remove profile picture
    @DeleteMapping("/remove-profile-pic")
    public ResponseEntity<String> removeProfilePic(Principal principal) {

        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not authenticated");
        }

        User user = userService.findByEmail(principal.getName());

        String imageName = user.getProfileImage();

        if (imageName == null || imageName.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("No profile picture to remove");
        }

        if (!imageName.startsWith("http")) {
            Path profileDir = Paths.get(uploadDir, "profile-pics")
                    .toAbsolutePath()
                    .normalize();

            Path imagePath = profileDir.resolve(imageName).normalize();

            if (imagePath.startsWith(profileDir)) {
                try {
                    Files.deleteIfExists(imagePath);
                } catch (IOException e) {
                    e.printStackTrace();
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                            .body("Failed to delete profile picture");
                }
            }
        }

        user.setProfileImage(null);
        userService.save(user);

        return ResponseEntity.ok("Profile picture removed successfully");
    }

}
