import axios from "axios";

const api = axios.create({
  baseURL: "https://vastralok-backend-production.up.railway.app",
});

api.interceptors.request.use(
  (config) => {
    
    const publicUrls = [
      "/api/auth/login",
      "/api/auth/register",
      "/api/auth/signup",
      "/api/auth/forgot-password",
      "/api/auth/reset-password"
    ];

    if (publicUrls.some(url => config.url.includes(url))) {
      return config; // 🔥 skip token
    }

    const token = localStorage.getItem("token");

    if (token && token !== "undefined") {
      config.headers.Authorization = `Bearer ${token}`;
    }

    return config;
  },
  (error) => Promise.reject(error)
);

export default api;
