package com.sareekart.service;

import com.sareekart.dto.product.ProductFilterRequest;
import com.sareekart.dto.product.ProductRequest;
import com.sareekart.dto.product.ProductResponse;
import com.sareekart.entity.Category;
import com.sareekart.entity.Product;
import com.sareekart.entity.ProductImage;
import com.sareekart.entity.ProductVariant;
import com.sareekart.exception.BadRequestException;
import com.sareekart.exception.ResourceNotFoundException;
import com.sareekart.repository.CategoryRepository;
import com.sareekart.repository.ProductRepository;
import com.sareekart.repository.ProductVariantRepository;
import com.sareekart.util.NullSafety;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductVariantRepository productVariantRepository;

    @Transactional(readOnly = true)
    public Page<ProductResponse> getProducts(int page, int size, String sortBy, String sortDir) {
        String cleanSortBy = sanitizeSortBy(sortBy);
        Sort sort = "desc".equalsIgnoreCase(sortDir)
            ? Sort.by(cleanSortBy).descending()
            : Sort.by(cleanSortBy).ascending();
        Pageable pageable = PageRequest.of(page, size, sort);
        return productRepository.findByActiveTrueOrderByCreatedAtDesc(pageable)
            .map(ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(String query, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return productRepository.searchProducts(query, pageable)
            .map(ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> filterProducts(ProductFilterRequest filter) {
        String cleanSortBy = sanitizeSortBy(filter.getSortBy());
        Sort sort = "desc".equalsIgnoreCase(filter.getSortDir())
            ? Sort.by(cleanSortBy).descending()
            : Sort.by(cleanSortBy).ascending();
        Pageable pageable = PageRequest.of(filter.getPage(), filter.getSize(), sort);

        return productRepository.filterProducts(
                filter.getCategoryId(),
                filter.getFabric(),
                filter.getOccasion(),
                filter.getMinPrice(),
                filter.getMaxPrice(),
                pageable
            ).map(ProductResponse::from);
    }

    private String sanitizeSortBy(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) return "createdAt";
        if ("price".equalsIgnoreCase(sortBy)) return "basePrice";
        if ("rating".equalsIgnoreCase(sortBy)) return "rating";
        if ("name".equalsIgnoreCase(sortBy)) return "name";
        if ("basePrice".equalsIgnoreCase(sortBy)) return "basePrice";
        if ("salePrice".equalsIgnoreCase(sortBy)) return "salePrice";
        if ("createdAt".equalsIgnoreCase(sortBy)) return "createdAt";
        return "createdAt";
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        Long nonNullId = NullSafety.requireNonNull(id, "id");
        Product product = productRepository.findById(nonNullId)
            .orElseThrow(() -> new ResourceNotFoundException("Product", "id", nonNullId));
        return ProductResponse.from(product);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductBySlug(String slug) {
        Product product = productRepository.findBySlug(slug)
            .orElseThrow(() -> new ResourceNotFoundException("Product", "slug", slug));
        return ProductResponse.from(product);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getRelatedProducts(Long categoryId, Long excludeId) {
        return productRepository.findRelatedProducts(categoryId, excludeId, PageRequest.of(0, 4))
            .stream()
            .map(ProductResponse::from)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getFeaturedProducts(int limit) {
        return productRepository.findByActiveTrueAndFeaturedTrue(PageRequest.of(0, limit))
            .stream()
            .map(ProductResponse::from)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<String> getAllFabrics() {
        return productRepository.findByActiveTrueOrderByCreatedAtDesc(Pageable.unpaged())
            .stream()
            .map(p -> p.getFabric())
            .distinct()
            .filter(f -> f != null && !f.isBlank())
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<String> getAllOccasions() {
        return productRepository.findByActiveTrueOrderByCreatedAtDesc(Pageable.unpaged())
            .stream()
            .map(p -> p.getOccasion())
            .distinct()
            .filter(o -> o != null && !o.isBlank())
            .collect(Collectors.toList());
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        if (productRepository.existsBySku(request.getSku())) {
            throw new BadRequestException("Product with this SKU already exists");
        }

        Long categoryId = NullSafety.requireNonNull(request.getCategoryId(), "categoryId");
        Category category = categoryRepository.findById(categoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Category", "id", categoryId));

        Product product = new Product();
        product.setName(request.getName());
        product.setSlug(request.getSlug() != null && !request.getSlug().isBlank()
            ? request.getSlug()
            : generateSlug(request.getName()));
        product.setDescription(request.getDescription());
        product.setShortDescription(request.getShortDescription());
        product.setBasePrice(request.getBasePrice());
        product.setSalePrice(request.getSalePrice());
        product.setCategory(category);
        product.setFabric(request.getFabric());
        product.setOccasion(request.getOccasion());
        product.setSku(request.getSku());
        product.setActive(request.getActive() != null ? request.getActive() : true);
        product.setFeatured(request.getFeatured() != null ? request.getFeatured() : false);
        product.setMetaTitle(request.getMetaTitle());
        product.setMetaDescription(request.getMetaDescription());
        product.setImages(new ArrayList<>());
        product.setVariants(new ArrayList<>());

        if (request.getImages() != null) {
            applyImages(product, request.getImages());
        }
        if (request.getVariants() != null) {
            applyVariants(product, request.getVariants(), false);
        }

        Product savedProduct = productRepository.save(product);
        log.info("Created product: {}", savedProduct.getName());
        return ProductResponse.from(savedProduct);
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        Long nonNullId = NullSafety.requireNonNull(id, "id");
        Product product = productRepository.findById(nonNullId)
            .orElseThrow(() -> new ResourceNotFoundException("Product", "id", nonNullId));

        if (request.getSku() != null && !request.getSku().equals(product.getSku())
                && productRepository.existsBySku(request.getSku())) {
            throw new BadRequestException("Product with this SKU already exists");
        }

        Long categoryId = NullSafety.requireNonNull(request.getCategoryId(), "categoryId");
        Category category = categoryRepository.findById(categoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Category", "id", categoryId));

        product.setName(request.getName());
        product.setSlug(request.getSlug() != null && !request.getSlug().isBlank() ? request.getSlug() : product.getSlug());
        product.setDescription(request.getDescription());
        product.setShortDescription(request.getShortDescription());
        product.setBasePrice(request.getBasePrice());
        product.setSalePrice(request.getSalePrice());
        product.setCategory(category);
        product.setFabric(request.getFabric());
        product.setOccasion(request.getOccasion());
        product.setSku(request.getSku());
        product.setActive(request.getActive());
        product.setFeatured(request.getFeatured());
        product.setMetaTitle(request.getMetaTitle());
        product.setMetaDescription(request.getMetaDescription());

        if (request.getImages() != null) {
            applyImages(product, request.getImages());
        }
        if (request.getVariants() != null) {
            applyVariants(product, request.getVariants(), true);
        }

        product = productRepository.save(product);
        log.info("Updated product: {}", product.getName());
        return ProductResponse.from(product);
    }

    private void applyImages(Product product, List<ProductRequest.ProductImageRequest> imageRequests) {
        // Mutate the managed PersistentBag in place rather than replacing it (orphanRemoval = true).
        product.getImages().clear();
        for (ProductRequest.ProductImageRequest img : imageRequests) {
            ProductImage image = new ProductImage();
            image.setProduct(product);
            image.setUrl(img.getUrl());
            image.setAltText(img.getAltText());
            image.setIsPrimary(img.getIsPrimary() != null ? img.getIsPrimary() : false);
            image.setSortOrder(img.getSortOrder() != null ? img.getSortOrder() : 0);
            product.getImages().add(image);
        }
    }

    private void applyVariants(
            Product product,
            List<ProductRequest.ProductVariantRequest> variantRequests,
            boolean flushRemovedBeforeSkuCheck) {
        boolean hadExisting = flushRemovedBeforeSkuCheck && !product.getVariants().isEmpty();
        product.getVariants().clear();
        if (hadExisting) {
            productRepository.flush();
        }
        Set<String> seenSkus = new HashSet<>();
        for (ProductRequest.ProductVariantRequest v : variantRequests) {
            String variantSku = v.getSku();
            if (variantSku != null && !variantSku.isBlank()) {
                if (!seenSkus.add(variantSku) || productVariantRepository.existsBySku(variantSku)) {
                    throw new BadRequestException("Variant with SKU " + variantSku + " already exists");
                }
            }
            ProductVariant variant = new ProductVariant();
            variant.setProduct(product);
            variant.setSize(v.getSize());
            variant.setColor(v.getColor());
            variant.setStockQuantity(v.getStockQuantity() != null ? v.getStockQuantity() : 0);
            variant.setPriceAdjustment(v.getPriceAdjustment() != null ? v.getPriceAdjustment() : BigDecimal.ZERO);
            variant.setSku(variantSku);
            variant.setActive(v.getActive() != null ? v.getActive() : true);
            product.getVariants().add(variant);
        }
    }

    @Transactional
    public void deleteProduct(Long id) {
        Long nonNullId = NullSafety.requireNonNull(id, "id");
        Product product = productRepository.findById(nonNullId)
            .orElseThrow(() -> new ResourceNotFoundException("Product", "id", nonNullId));
        product.setActive(false);
        productRepository.save(product);
        log.info("Deactivated product: {}", product.getName());
    }

    @Transactional
    public ProductResponse updateStock(Long id, Integer stockQuantity) {
        Long nonNullId = NullSafety.requireNonNull(id, "id");
        Product product = productRepository.findById(nonNullId)
            .orElseThrow(() -> new ResourceNotFoundException("Product", "id", nonNullId));

        if (product.getVariants().isEmpty()) {
            ProductVariant variant = new ProductVariant();
            variant.setProduct(product);
            variant.setStockQuantity(stockQuantity);
            variant.setActive(true);
            productVariantRepository.save(variant);
            product.getVariants().add(variant);
        } else {
            ProductVariant variant = product.getVariants().get(0);
            variant.setStockQuantity(stockQuantity);
            productVariantRepository.save(variant);
        }

        product = productRepository.save(product);
        return ProductResponse.from(product);
    }

    private String generateSlug(String name) {
        String slug = name.toLowerCase()
            .replaceAll("[^a-z0-9\\s-]", "")
            .replaceAll("\\s+", "-")
            .replaceAll("-+", "-")
            .replaceAll("^-|-$", "");

        String baseSlug = slug;
        int counter = 1;
        while (productRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + counter++;
        }
        return slug;
    }
}