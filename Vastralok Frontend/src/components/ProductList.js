// src/pages/ProductList.js
import React, { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import ProductGrid from "../components/ProductGrid";
import api from "../axiosConfig";
function ProductList() {
  const { main, sub } = useParams();
  const [allProducts, setAllProducts] = useState([]);
  const [filteredProducts, setFilteredProducts] = useState([]);

  useEffect(() => {
  api.get("/api/products")
    .then((res) => setAllProducts(res.data))
    .catch((err) => console.error("Error fetching products:", err));
}, []);

  useEffect(() => {
    if (allProducts.length > 0) {
      const filtered = allProducts.filter(
        (p) =>
          p.mainCategory.toLowerCase() === main.toLowerCase() &&
          p.subCategory.toLowerCase() === sub.toLowerCase()
      );
      setFilteredProducts(filtered);
    }
  }, [allProducts, main, sub]);

  return (
    <div>
      <h2>
        Showing {sub} in {main}
      </h2>
      <ProductGrid products={filteredProducts} />
    </div>
  );
}

export default ProductList;
