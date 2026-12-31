# Wholesale Product & Category Management

## 1. Product Attributes & Units
Implemented in [Product.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/entity/Product.java) and [ProductManagementService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/ProductManagementService.java):
- **Selling & Inventory Units (`ProductUnit`):** `KG`, `GRAM`, `TONNE`, `PIECE`, `BAG`, `CRATE`, `BUNCH`, `BOX` with per-product `inventoryUnit` and `unitConversionFactor` (e.g., `1 BAG = 25.000 KG`).
- **Quality Grades (`QualityGrade`):** `PREMIUM`, `GRADE_A`, `GRADE_B`, `GRADE_C`.
- **SKU Generation ([SkuGeneratorService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/SkuGeneratorService.java)):** `AWM-<3CHAR>-<4DIGIT>` backed by `sku_sequences` row locking and unique database constraint `uk_products_sku`.
- **Soft Deletion:** Referenced products transition to `ProductStatus.ARCHIVED` rather than physical deletion.

## 2. Category Management
- Implemented in [CategoryManagementService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/CategoryManagementService.java) and [CategoryManagement.jsx](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/pages/admin/CategoryManagement.jsx).
- Supports parent-child categories, display order, active toggling, and refuses deletion if products or child categories exist.

## 3. Product Image Storage
- [ImageStorageService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/ImageStorageService.java) & [LocalImageStorageService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/LocalImageStorageService.java) store uploaded files outside `target/` under `APP_UPLOAD_DIR` (`./uploads/products/`), validate magic bytes (JPG/JPEG/PNG/WEBP), enforce `5 MB` and `4096x4096` bounds, re-encode JPG/PNG to strip EXIF metadata, and serve via [UploadsController.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/controller/UploadsController.java).
