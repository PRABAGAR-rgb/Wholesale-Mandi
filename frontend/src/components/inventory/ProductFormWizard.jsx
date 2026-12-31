import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  ImagePlus,
  Plus,
  Star,
  Trash2,
  Upload,
} from 'lucide-react';
import Button from '../common/Button';
import ErrorMessage from '../common/ErrorMessage';
import LoadingSpinner from '../common/LoadingSpinner';
import { getAdminCategories, getCategories } from '../../services/categoryService';
import { inventoryService } from '../../services/inventoryService';
import { getProductImageSrc, handleImageError, FALLBACK_PRODUCT_IMAGE } from '../../utils/imageFallback';
import { FRESHNESS_OPTIONS, QUALITY_GRADE_OPTIONS, UNIT_OPTIONS } from '../../constants/inventoryOptions';

const STEPS = [
  { id: 1, label: 'Basic Info' },
  { id: 2, label: 'Product Images' },
  { id: 3, label: 'Pricing & Tiers' },
  { id: 4, label: 'Inventory' },
  { id: 5, label: 'Review & Submit' },
];

export default function ProductFormWizard({
  scope = 'admin',
  productId = null,
  backRoute,
}) {
  const isAdmin = scope === 'admin';
  const isEdit = Boolean(productId);
  const navigate = useNavigate();

  const [step, setStep] = useState(1);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [categories, setCategories] = useState([]);
  const [suppliers, setSuppliers] = useState([]);

  // Core form fields
  const [form, setForm] = useState({
    name: '',
    categoryId: '',
    supplierId: '',
    qualityGrade: 'GRADE_A',
    originLocation: '',
    organic: false,
    featured: false,
    shortDescription: '',
    description: '',
    baseUnit: 'KG',
    inventoryUnit: 'KG',
    unitConversionFactor: '1.000',
    basePrice: '',
    minimumOrderQuantity: '10',
    quantityIncrement: '5',
    lowStockThreshold: '25',
    storageInstructions: '',
    seasonalAvailability: 'Year-round',
  });

  // Bulk pricing tiers
  const [tiers, setTiers] = useState([]);

  // Optional opening stock (for creation)
  const [includeOpeningStock, setIncludeOpeningStock] = useState(false);
  const [openingStock, setOpeningStock] = useState({
    quantity: '',
    purchaseCostPerUnit: '',
    batchNumber: '',
    harvestDate: '',
    receivedDate: '',
    expiryDate: '',
    freshnessLevel: 'FRESH',
    storageLocation: '',
    inspectionNotes: '',
  });

  // Images (for edit: persisted ProductImageDto; for create: queued local Files with object URLs)
  const [persistedImages, setPersistedImages] = useState([]);
  const [pendingFiles, setPendingFiles] = useState([]);
  const [uploadingImage, setUploadingImage] = useState(false);

  useEffect(() => {
    let active = true;
    async function init() {
      setLoading(true);
      setError('');
      try {
        const catData = isAdmin ? await getAdminCategories() : await getCategories();
        if (!active) return;
        const activeCats = (catData || []).filter((c) => c.active !== false);
        setCategories(activeCats);

        if (isAdmin) {
          const supData = await inventoryService.listApprovedSuppliers();
          if (!active) return;
          setSuppliers(supData || []);
        }

        if (isEdit) {
          const existing = await inventoryService.getManagedProduct(scope, productId);
          if (!active) return;
          setForm({
            name: existing.name || '',
            categoryId: String(existing.categoryId || ''),
            supplierId: String(existing.supplierId || ''),
            qualityGrade: existing.qualityGrade || 'GRADE_A',
            originLocation: existing.originLocation || '',
            organic: Boolean(existing.organic),
            featured: Boolean(existing.featured),
            shortDescription: existing.shortDescription || '',
            description: existing.description || '',
            baseUnit: existing.baseUnit || 'KG',
            inventoryUnit: existing.inventoryUnit || existing.baseUnit || 'KG',
            unitConversionFactor: String(existing.unitConversionFactor || '1.000'),
            basePrice: String(existing.basePrice ?? ''),
            minimumOrderQuantity: String(existing.minimumOrderQuantity ?? '1'),
            quantityIncrement: String(existing.quantityIncrement ?? '1'),
            lowStockThreshold: String(existing.lowStockThreshold ?? '10'),
            storageInstructions: existing.storageInstructions || '',
            seasonalAvailability: existing.seasonalAvailability || '',
          });
          setTiers(
            (existing.bulkPricingTiers || []).map((t) => ({
              minimumQuantity: String(t.minimumQuantity),
              maximumQuantity: t.maximumQuantity != null ? String(t.maximumQuantity) : '',
              pricePerUnit: String(t.pricePerUnit),
            }))
          );
          setPersistedImages(existing.images || []);
        } else if (activeCats.length > 0) {
          setForm((prev) => ({ ...prev, categoryId: String(activeCats[0].id) }));
        }
      } catch (err) {
        if (active) setError(err?.message || 'Unable to initialize product form.');
      } finally {
        if (active) setLoading(false);
      }
    }
    init();
    return () => {
      active = false;
    };
  }, [scope, isAdmin, isEdit, productId]);

  const validateStep = (targetStep) => {
    setError('');
    if (targetStep === 1) {
      if (!form.name.trim()) return 'Product name is required.';
      if (!form.categoryId) return 'Category is required.';
      if (isAdmin && !form.supplierId) return 'Supplier selection is required.';
    }
    if (targetStep === 3) {
      if (!form.basePrice || Number(form.basePrice) <= 0) return 'Base selling price must be positive.';
      if (!form.minimumOrderQuantity || Number(form.minimumOrderQuantity) <= 0) {
        return 'Minimum order quantity must be greater than zero.';
      }
      if (!form.quantityIncrement || Number(form.quantityIncrement) <= 0) {
        return 'Quantity increment must be greater than zero.';
      }
      if (Number(form.quantityIncrement) > Number(form.minimumOrderQuantity)) {
        return 'Quantity increment cannot exceed minimum order quantity.';
      }
      for (const t of tiers) {
        if (!t.minimumQuantity || Number(t.minimumQuantity) <= 0 || !t.pricePerUnit || Number(t.pricePerUnit) <= 0) {
          return 'Every bulk pricing tier must specify a positive minimum quantity and unit price.';
        }
        if (t.maximumQuantity && Number(t.maximumQuantity) < Number(t.minimumQuantity)) {
          return 'Bulk tier maximum quantity cannot be smaller than minimum quantity.';
        }
      }
    }
    if (targetStep === 4 && !isEdit && includeOpeningStock) {
      if (!openingStock.quantity || Number(openingStock.quantity) <= 0) {
        return 'Opening stock quantity must be positive.';
      }
      if (openingStock.purchaseCostPerUnit === '' || Number(openingStock.purchaseCostPerUnit) < 0) {
        return 'Opening stock purchase cost must be zero or positive.';
      }
    }
    return '';
  };

  const handleNext = () => {
    const errMsg = validateStep(step);
    if (errMsg) {
      setError(errMsg);
      return;
    }
    setStep((s) => Math.min(5, s + 1));
  };

  const handleSelectImageFiles = async (event) => {
    const files = Array.from(event.target.files || []);
    event.target.value = '';
    if (files.length === 0) return;

    for (const file of files) {
      if (file.size > 5 * 1024 * 1024) {
        setError(`'${file.name}' exceeds the 5 MB limit.`);
        return;
      }
    }

    if (isEdit) {
      setUploadingImage(true);
      setError('');
      try {
        for (let idx = 0; idx < files.length; idx++) {
          const uploaded = await inventoryService.uploadProductImage(scope, productId, files[idx], {
            altText: form.name,
            primary: persistedImages.length === 0 && idx === 0,
          });
          setPersistedImages((prev) => [...prev, uploaded]);
        }
      } catch (err) {
        setError(err?.message || 'Image upload failed.');
      } finally {
        setUploadingImage(false);
      }
    } else {
      const additions = files.map((file, idx) => ({
        file,
        previewUrl: URL.createObjectURL(file),
        primary: pendingFiles.length === 0 && idx === 0,
      }));
      setPendingFiles((prev) => [...prev, ...additions]);
    }
  };

  const handleDeletePersistedImage = async (imageId) => {
    try {
      await inventoryService.deleteProductImage(scope, productId, imageId);
      setPersistedImages((prev) => prev.filter((img) => img.id !== imageId));
    } catch (err) {
      setError(err?.message || 'Unable to remove image.');
    }
  };

  const handleMakePrimaryPersisted = async (imageId) => {
    try {
      const updated = await inventoryService.reorderProductImages(
        scope,
        productId,
        persistedImages.map((i) => i.id),
        imageId
      );
      setPersistedImages(updated);
    } catch (err) {
      setError(err?.message || 'Unable to set primary image.');
    }
  };

  const handleSubmitProduct = async ({ submitForApproval = false, publishImmediately = false }) => {
    for (const s of [1, 3, 4]) {
      const msg = validateStep(s);
      if (msg) {
        setError(msg);
        setStep(s);
        return;
      }
    }

    setSubmitting(true);
    setError('');
    try {
      const payload = {
        name: form.name.trim(),
        categoryId: Number(form.categoryId),
        supplierId: isAdmin ? Number(form.supplierId) : undefined,
        shortDescription: form.shortDescription.trim() || null,
        description: form.description.trim() || null,
        baseUnit: form.baseUnit,
        inventoryUnit: form.inventoryUnit || form.baseUnit,
        unitConversionFactor: Number(form.unitConversionFactor || 1),
        basePrice: Number(form.basePrice),
        minimumOrderQuantity: Number(form.minimumOrderQuantity),
        quantityIncrement: Number(form.quantityIncrement),
        lowStockThreshold: Number(form.lowStockThreshold || 10),
        qualityGrade: form.qualityGrade,
        originLocation: form.originLocation.trim() || null,
        storageInstructions: form.storageInstructions.trim() || null,
        seasonalAvailability: form.seasonalAvailability.trim() || null,
        organic: Boolean(form.organic),
        featured: isAdmin ? Boolean(form.featured) : false,
        submitForApproval,
        publishImmediately,
        bulkPricingTiers: tiers.map((t) => ({
          minimumQuantity: Number(t.minimumQuantity),
          maximumQuantity: t.maximumQuantity ? Number(t.maximumQuantity) : null,
          pricePerUnit: Number(t.pricePerUnit),
          active: true,
        })),
        openingStock:
          !isEdit && includeOpeningStock
            ? {
                quantity: Number(openingStock.quantity),
                purchaseCostPerUnit: Number(openingStock.purchaseCostPerUnit),
                batchNumber: openingStock.batchNumber.trim() || null,
                harvestDate: openingStock.harvestDate || null,
                receivedDate: openingStock.receivedDate || null,
                expiryDate: openingStock.expiryDate || null,
                freshnessLevel: openingStock.freshnessLevel,
                storageLocation: openingStock.storageLocation.trim() || null,
                inspectionNotes: openingStock.inspectionNotes.trim() || null,
              }
            : null,
      };

      let saved;
      if (isEdit) {
        saved = await inventoryService.updateManagedProduct(scope, productId, payload);
      } else {
        saved = await inventoryService.createManagedProduct(scope, payload);
        for (const item of pendingFiles) {
          await inventoryService.uploadProductImage(scope, saved.id, item.file, {
            altText: saved.name,
            primary: item.primary,
          });
        }
      }

      navigate(backRoute);
    } catch (err) {
      setError(err?.message || 'Unable to save product.');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Preparing wholesale product editor..." />;
  }

  return (
    <div className="space-y-6">
      {/* Stepper Header */}
      <div className="flex flex-wrap items-center gap-2 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
        {STEPS.map((s) => (
          <button
            key={s.id}
            type="button"
            onClick={() => setStep(s.id)}
            className={`flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-semibold transition cursor-pointer ${
              step === s.id
                ? 'bg-primary text-white shadow-xs'
                : step > s.id
                ? 'bg-emerald-50 text-emerald-700'
                : 'bg-gray-50 text-muted'
            }`}
          >
            <span className="flex h-5 w-5 items-center justify-center rounded-full bg-white/20 text-[11px] font-bold">
              {step > s.id ? <CheckCircle2 className="h-4 w-4" /> : s.id}
            </span>
            <span>{s.label}</span>
          </button>
        ))}
      </div>

      {error && <ErrorMessage message={error} />}

      <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
        {step === 1 && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label className="mb-1 block text-xs font-semibold text-dark">Product Name *</label>
              <input
                type="text"
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                placeholder="e.g., Nashik Red Onion"
                className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Category *</label>
              <select
                value={form.categoryId}
                onChange={(e) => setForm({ ...form, categoryId: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
              >
                <option value="">Select category</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>

            {isAdmin && (
              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Approved Supplier *</label>
                <select
                  value={form.supplierId}
                  onChange={(e) => setForm({ ...form, supplierId: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                >
                  <option value="">Select supplier</option>
                  {suppliers.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.supplierName}
                    </option>
                  ))}
                </select>
              </div>
            )}

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Quality Grade *</label>
              <select
                value={form.qualityGrade}
                onChange={(e) => setForm({ ...form, qualityGrade: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
              >
                {QUALITY_GRADE_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Origin Location</label>
              <input
                type="text"
                value={form.originLocation}
                onChange={(e) => setForm({ ...form, originLocation: e.target.value })}
                placeholder="e.g., Nashik, Maharashtra"
                className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
              />
            </div>

            <div className="flex flex-wrap items-center gap-6 sm:col-span-2">
              <label className="inline-flex items-center gap-2 text-sm font-medium text-dark">
                <input
                  type="checkbox"
                  checked={form.organic}
                  onChange={(e) => setForm({ ...form, organic: e.target.checked })}
                  className="h-4 w-4 accent-primary"
                />
                Certified Organic Produce
              </label>

              {isAdmin && (
                <label className="inline-flex items-center gap-2 text-sm font-medium text-dark">
                  <input
                    type="checkbox"
                    checked={form.featured}
                    onChange={(e) => setForm({ ...form, featured: e.target.checked })}
                    className="h-4 w-4 accent-primary"
                  />
                  Feature on Homepage
                </label>
              )}
            </div>

            <div className="sm:col-span-2">
              <label className="mb-1 block text-xs font-semibold text-dark">Short Description</label>
              <input
                type="text"
                value={form.shortDescription}
                onChange={(e) => setForm({ ...form, shortDescription: e.target.value })}
                placeholder="Concise wholesale summary for product cards"
                className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
              />
            </div>

            <div className="sm:col-span-2">
              <label className="mb-1 block text-xs font-semibold text-dark">Detailed Description</label>
              <textarea
                rows={4}
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                placeholder="Harvest details, grading standards, packaging type..."
                className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
              />
            </div>
          </div>
        )}

        {step === 2 && (
          <div className="space-y-4">
            <div className="flex flex-col items-start justify-between gap-3 sm:flex-row sm:items-center">
              <div>
                <h3 className="font-display text-base font-bold text-dark">
                  Product Images (JPG, PNG, WEBP — max 5 MB)
                </h3>
                <p className="text-xs text-muted">
                  Validated server-side with EXIF metadata stripping. Mark one image as Primary.
                </p>
              </div>
              <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark">
                <Upload className="h-4 w-4" />
                {uploadingImage ? 'Uploading...' : 'Select Images'}
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  multiple
                  disabled={uploadingImage}
                  onChange={handleSelectImageFiles}
                  className="hidden"
                />
              </label>
            </div>

            {isEdit ? (
              persistedImages.length === 0 ? (
                <div className="flex flex-col items-center justify-center rounded-2xl border-2 border-dashed border-gray-200 p-10 text-center text-sm text-muted">
                  <ImagePlus className="mb-2 h-8 w-8 text-primary/60" />
                  No uploaded images yet. Select JPG, PNG, or WEBP files above.
                </div>
              ) : (
                <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
                  {persistedImages.map((img) => (
                    <div key={img.id} className="overflow-hidden rounded-xl border border-gray-200 bg-surface">
                      <img
                        src={getProductImageSrc(img.imageUrl)}
                        alt={img.altText || form.name}
                        onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
                        className="h-36 w-full object-cover"
                      />
                      <div className="flex items-center justify-between p-2 text-xs">
                        <button
                          type="button"
                          onClick={() => handleMakePrimaryPersisted(img.id)}
                          className={`inline-flex items-center gap-1 font-semibold cursor-pointer ${
                            img.primary ? 'text-amber-600' : 'text-muted hover:text-dark'
                          }`}
                        >
                          <Star className="h-3.5 w-3.5 fill-current" />
                          {img.primary ? 'Primary' : 'Set Primary'}
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDeletePersistedImage(img.id)}
                          className="text-danger hover:underline cursor-pointer"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )
            ) : pendingFiles.length === 0 ? (
              <div className="flex flex-col items-center justify-center rounded-2xl border-2 border-dashed border-gray-200 p-10 text-center text-sm text-muted">
                <ImagePlus className="mb-2 h-8 w-8 text-primary/60" />
                Selected images will be uploaded automatically when the product is saved.
              </div>
            ) : (
              <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
                {pendingFiles.map((item, idx) => (
                  <div key={item.previewUrl} className="overflow-hidden rounded-xl border border-gray-200 bg-surface">
                    <img src={item.previewUrl} alt={item.file.name} className="h-36 w-full object-cover" />
                    <div className="flex items-center justify-between p-2 text-xs">
                      <button
                        type="button"
                        onClick={() =>
                          setPendingFiles((prev) =>
                            prev.map((p, i) => ({ ...p, primary: i === idx }))
                          )
                        }
                        className={`inline-flex items-center gap-1 font-semibold cursor-pointer ${
                          item.primary ? 'text-amber-600' : 'text-muted'
                        }`}
                      >
                        <Star className="h-3.5 w-3.5 fill-current" />
                        {item.primary ? 'Primary' : 'Set Primary'}
                      </button>
                      <button
                        type="button"
                        onClick={() => setPendingFiles((prev) => prev.filter((_, i) => i !== idx))}
                        className="text-danger cursor-pointer"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {step === 3 && (
          <div className="space-y-6">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Selling Unit *</label>
                <select
                  value={form.baseUnit}
                  onChange={(e) => setForm({ ...form, baseUnit: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                >
                  {UNIT_OPTIONS.map((u) => (
                    <option key={u.value} value={u.value}>
                      {u.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Inventory Unit</label>
                <select
                  value={form.inventoryUnit}
                  onChange={(e) => setForm({ ...form, inventoryUnit: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                >
                  {UNIT_OPTIONS.map((u) => (
                    <option key={u.value} value={u.value}>
                      {u.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">
                  Conversion Qty (e.g. 25 kg per bag)
                </label>
                <input
                  type="number"
                  step="0.001"
                  min="0.001"
                  value={form.unitConversionFactor}
                  onChange={(e) => setForm({ ...form, unitConversionFactor: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Base Selling Price (₹) *</label>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  value={form.basePrice}
                  onChange={(e) => setForm({ ...form, basePrice: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Minimum Order Quantity *</label>
                <input
                  type="number"
                  step="0.001"
                  min="0.001"
                  value={form.minimumOrderQuantity}
                  onChange={(e) => setForm({ ...form, minimumOrderQuantity: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Quantity Increment *</label>
                <input
                  type="number"
                  step="0.001"
                  min="0.001"
                  value={form.quantityIncrement}
                  onChange={(e) => setForm({ ...form, quantityIncrement: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                />
              </div>
            </div>

            <div className="border-t border-gray-100 pt-4">
              <div className="mb-3 flex items-center justify-between">
                <div>
                  <h4 className="font-display text-sm font-bold text-dark">
                    Wholesale Bulk Pricing Tiers
                  </h4>
                  <p className="text-xs text-muted">Non-overlapping quantity slabs (all-units pricing).</p>
                </div>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() =>
                    setTiers((prev) => [
                      ...prev,
                      { minimumQuantity: '', maximumQuantity: '', pricePerUnit: '' },
                    ])
                  }
                >
                  <Plus className="h-3.5 w-3.5" /> Add Tier
                </Button>
              </div>

              <div className="space-y-2">
                {tiers.map((tier, idx) => (
                  <div key={idx} className="grid grid-cols-1 gap-2 sm:grid-cols-4 sm:items-center">
                    <input
                      type="number"
                      step="0.001"
                      placeholder="Min Qty"
                      value={tier.minimumQuantity}
                      onChange={(e) =>
                        setTiers((prev) =>
                          prev.map((t, i) => (i === idx ? { ...t, minimumQuantity: e.target.value } : t))
                        )
                      }
                      className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    />
                    <input
                      type="number"
                      step="0.001"
                      placeholder="Max Qty (optional)"
                      value={tier.maximumQuantity}
                      onChange={(e) =>
                        setTiers((prev) =>
                          prev.map((t, i) => (i === idx ? { ...t, maximumQuantity: e.target.value } : t))
                        )
                      }
                      className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    />
                    <input
                      type="number"
                      step="0.01"
                      placeholder="Price per Unit (₹)"
                      value={tier.pricePerUnit}
                      onChange={(e) =>
                        setTiers((prev) =>
                          prev.map((t, i) => (i === idx ? { ...t, pricePerUnit: e.target.value } : t))
                        )
                      }
                      className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    />
                    <button
                      type="button"
                      onClick={() => setTiers((prev) => prev.filter((_, i) => i !== idx))}
                      className="inline-flex items-center gap-1 text-xs font-semibold text-danger hover:underline cursor-pointer"
                    >
                      <Trash2 className="h-3.5 w-3.5" /> Remove
                    </button>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}

        {step === 4 && (
          <div className="space-y-5">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Low-Stock Threshold</label>
                <input
                  type="number"
                  step="0.001"
                  min="0"
                  value={form.lowStockThreshold}
                  onChange={(e) => setForm({ ...form, lowStockThreshold: e.target.value })}
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Seasonal Availability</label>
                <input
                  type="text"
                  value={form.seasonalAvailability}
                  onChange={(e) => setForm({ ...form, seasonalAvailability: e.target.value })}
                  placeholder="e.g., Year-round or Nov–Mar"
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-dark">Storage Instructions</label>
                <input
                  type="text"
                  value={form.storageInstructions}
                  onChange={(e) => setForm({ ...form, storageInstructions: e.target.value })}
                  placeholder="e.g., Cool, dry ventilated crates (10–15°C)"
                  className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm focus:border-primary focus:outline-none"
                />
              </div>
            </div>

            {!isEdit && (
              <div className="rounded-2xl border border-gray-100 bg-surface p-4">
                <label className="inline-flex items-center gap-2 text-sm font-bold text-dark">
                  <input
                    type="checkbox"
                    checked={includeOpeningStock}
                    onChange={(e) => setIncludeOpeningStock(e.target.checked)}
                    className="h-4 w-4 accent-primary"
                  />
                  Record Opening Stock Batch via Inventory Engine
                </label>

                {includeOpeningStock && (
                  <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-3">
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-dark">Opening Quantity *</label>
                      <input
                        type="number"
                        step="0.001"
                        value={openingStock.quantity}
                        onChange={(e) => setOpeningStock({ ...openingStock, quantity: e.target.value })}
                        className="w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-dark">Purchase Cost / Unit (₹) *</label>
                      <input
                        type="number"
                        step="0.01"
                        value={openingStock.purchaseCostPerUnit}
                        onChange={(e) =>
                          setOpeningStock({ ...openingStock, purchaseCostPerUnit: e.target.value })
                        }
                        className="w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-dark">Batch Number (optional)</label>
                      <input
                        type="text"
                        value={openingStock.batchNumber}
                        onChange={(e) => setOpeningStock({ ...openingStock, batchNumber: e.target.value })}
                        placeholder="Auto-generated if blank"
                        className="w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-dark">Freshness</label>
                      <select
                        value={openingStock.freshnessLevel}
                        onChange={(e) => setOpeningStock({ ...openingStock, freshnessLevel: e.target.value })}
                        className="w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                      >
                        {FRESHNESS_OPTIONS.map((f) => (
                          <option key={f.value} value={f.value}>
                            {f.label}
                          </option>
                        ))}
                      </select>
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-dark">Expiry / Best-Before Date</label>
                      <input
                        type="date"
                        value={openingStock.expiryDate}
                        onChange={(e) => setOpeningStock({ ...openingStock, expiryDate: e.target.value })}
                        className="w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-dark">Storage Location</label>
                      <input
                        type="text"
                        value={openingStock.storageLocation}
                        onChange={(e) =>
                          setOpeningStock({ ...openingStock, storageLocation: e.target.value })
                        }
                        placeholder="e.g., Cold Bay A2"
                        className="w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>
        )}

        {step === 5 && (
          <div className="space-y-4 text-sm">
            <h3 className="font-display text-lg font-bold text-dark">Review Product Configuration</h3>
            <div className="grid grid-cols-1 gap-3 rounded-xl bg-mint-bg/60 p-4 sm:grid-cols-3">
              <div>
                <span className="text-xs text-muted">Name</span>
                <p className="font-semibold text-dark">{form.name}</p>
              </div>
              <div>
                <span className="text-xs text-muted">Quality Grade</span>
                <p className="font-semibold text-dark">{form.qualityGrade}</p>
              </div>
              <div>
                <span className="text-xs text-muted">Base Selling Price</span>
                <p className="font-semibold text-primary">
                  ₹{form.basePrice} / {form.baseUnit}
                </p>
              </div>
              <div>
                <span className="text-xs text-muted">MOQ / Step</span>
                <p className="font-semibold text-dark">
                  {form.minimumOrderQuantity} / {form.quantityIncrement} {form.baseUnit}
                </p>
              </div>
              <div>
                <span className="text-xs text-muted">Low-Stock Threshold</span>
                <p className="font-semibold text-dark">
                  {form.lowStockThreshold} {form.baseUnit}
                </p>
              </div>
              <div>
                <span className="text-xs text-muted">Bulk Tiers</span>
                <p className="font-semibold text-dark">{tiers.length} tier(s)</p>
              </div>
            </div>

            {!isAdmin && isEdit && (
              <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
                Note: Changing name, category, unit, quality grade, MOQ, or price on a live approved product triggers administrator reapproval while keeping the approved customer listing intact.
              </p>
            )}
          </div>
        )}

        {/* Navigation Footer */}
        <div className="mt-6 flex flex-wrap items-center justify-between gap-3 border-t border-gray-100 pt-4">
          <div className="flex items-center gap-2">
            <Button variant="ghost" size="sm" onClick={() => navigate(backRoute)}>
              Cancel
            </Button>
            {step > 1 && (
              <Button variant="outline" size="sm" onClick={() => setStep((s) => s - 1)}>
                <ArrowLeft className="h-4 w-4" /> Previous
              </Button>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {step < 5 ? (
              <Button variant="primary" size="sm" onClick={handleNext}>
                Next <ArrowRight className="h-4 w-4" />
              </Button>
            ) : (
              <>
                <Button
                  variant="outline"
                  size="sm"
                  loading={submitting}
                  onClick={() => handleSubmitProduct({ submitForApproval: false, publishImmediately: false })}
                >
                  Save {isEdit ? 'Changes' : 'as Draft'}
                </Button>
                {!isAdmin ? (
                  <Button
                    variant="primary"
                    size="sm"
                    loading={submitting}
                    onClick={() => handleSubmitProduct({ submitForApproval: true, publishImmediately: false })}
                  >
                    Submit for Approval
                  </Button>
                ) : (
                  <Button
                    variant="primary"
                    size="sm"
                    loading={submitting}
                    onClick={() => handleSubmitProduct({ submitForApproval: false, publishImmediately: true })}
                  >
                    {isEdit ? 'Save & Update' : 'Publish Product'}
                  </Button>
                )}
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
