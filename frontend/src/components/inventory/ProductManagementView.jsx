import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Archive,
  Check,
  Edit3,
  Eye,
  Package,
  PlusCircle,
  Power,
  RefreshCw,
  Search,
  Send,
  X,
} from 'lucide-react';
import Button from '../common/Button';
import ConfirmDialog from '../common/ConfirmDialog';
import EmptyState from '../common/EmptyState';
import ErrorMessage from '../common/ErrorMessage';
import LoadingSpinner from '../common/LoadingSpinner';
import Modal from '../common/Modal';
import Pagination from '../common/Pagination';
import { getAdminCategories, getCategories } from '../../services/categoryService';
import { inventoryService } from '../../services/inventoryService';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';
import { FALLBACK_PRODUCT_IMAGE, getProductImageSrc, handleImageError } from '../../utils/imageFallback';
import { ProductStatusBadge, StockLevelBadge } from './StatusBadges';

export default function ProductManagementView({
  scope = 'admin',
  addRoute,
  editRouteBuilder,
  fixedStatus = '',
}) {
  const isAdmin = scope === 'admin';

  const [products, setProducts] = useState([]);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [categories, setCategories] = useState([]);
  const [suppliers, setSuppliers] = useState([]);

  const [search, setSearch] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [supplierId, setSupplierId] = useState('');
  const [statusFilter, setStatusFilter] = useState(fixedStatus);
  const [stockFilter, setStockFilter] = useState('');
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionBanner, setActionBanner] = useState('');

  const [inspectTarget, setInspectTarget] = useState(null);
  const [confirmState, setConfirmState] = useState(null);
  const [rejectModal, setRejectModal] = useState(null);
  const [rejectReason, setRejectReason] = useState('');
  const [processingId, setProcessingId] = useState(null);

  const loadReferenceData = useCallback(async () => {
    try {
      const catList = isAdmin ? await getAdminCategories() : await getCategories();
      setCategories(catList || []);
      if (isAdmin) {
        const supList = await inventoryService.listApprovedSuppliers();
        setSuppliers(supList || []);
      }
    } catch {
      // Reference dropdowns fail softly
    }
  }, [isAdmin]);

  const loadProducts = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await inventoryService.listManagedProducts(scope, {
        search: search.trim() || undefined,
        categoryId: categoryId || undefined,
        supplierId: isAdmin && supplierId ? supplierId : undefined,
        status: (fixedStatus || statusFilter) || undefined,
        page,
        size: 12,
      });
      let content = data?.content || [];
      if (stockFilter === 'LOW_STOCK') {
        content = content.filter((p) => p.lowStock && !p.outOfStock);
      } else if (stockFilter === 'OUT_OF_STOCK') {
        content = content.filter((p) => p.outOfStock || Number(p.sellableStock) <= 0);
      } else if (stockFilter === 'IN_STOCK') {
        content = content.filter((p) => Number(p.sellableStock) > 0 && !p.lowStock);
      }
      setProducts(content);
      setTotalPages(data?.totalPages || 0);
      setTotalElements(data?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load wholesale products.');
    } finally {
      setLoading(false);
    }
  }, [scope, search, categoryId, supplierId, isAdmin, fixedStatus, statusFilter, stockFilter, page]);

  useEffect(() => {
    loadReferenceData();
  }, [loadReferenceData]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  const runAction = async (fn, successMsg, targetId) => {
    setProcessingId(targetId);
    setError('');
    setActionBanner('');
    try {
      await fn();
      setActionBanner(successMsg);
      await loadProducts();
    } catch (err) {
      setError(err?.message || 'Operation failed.');
    } finally {
      setProcessingId(null);
      setConfirmState(null);
    }
  };

  const handleRejectSubmit = async () => {
    if (!rejectModal || !rejectReason.trim()) return;
    await runAction(
      () => inventoryService.rejectProduct(rejectModal.id, rejectReason.trim()),
      `Product '${rejectModal.name}' returned with feedback.`,
      rejectModal.id
    );
    setRejectModal(null);
    setRejectReason('');
  };

  return (
    <div className="space-y-5">
      {/* Toolbar */}
      <div className="rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <div className="grid flex-1 grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-muted" aria-hidden="true" />
              <input
                type="search"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder="Search name or SKU..."
                className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm focus:border-primary focus:outline-none"
              />
            </div>

            <select
              value={categoryId}
              onChange={(e) => {
                setCategoryId(e.target.value);
                setPage(0);
              }}
              aria-label="Filter by category"
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
            >
              <option value="">All Categories</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.name}
                </option>
              ))}
            </select>

            {isAdmin && (
              <select
                value={supplierId}
                onChange={(e) => {
                  setSupplierId(e.target.value);
                  setPage(0);
                }}
                aria-label="Filter by supplier"
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
              >
                <option value="">All Suppliers</option>
                {suppliers.map((sup) => (
                  <option key={sup.id} value={sup.id}>
                    {sup.supplierName}
                  </option>
                ))}
              </select>
            )}

            {!fixedStatus && (
              <select
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value);
                  setPage(0);
                }}
                aria-label="Filter by approval status"
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
              >
                <option value="">All Statuses</option>
                <option value="ACTIVE">Active</option>
                <option value="PENDING_APPROVAL">Pending Approval</option>
                <option value="APPROVED">Approved (Unpublished)</option>
                <option value="DRAFT">Draft</option>
                <option value="REJECTED">Rejected</option>
                <option value="INACTIVE">Inactive</option>
                <option value="ARCHIVED">Archived</option>
              </select>
            )}

            <select
              value={stockFilter}
              onChange={(e) => setStockFilter(e.target.value)}
              aria-label="Filter by stock status"
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
            >
              <option value="">All Stock Levels</option>
              <option value="IN_STOCK">In Stock</option>
              <option value="LOW_STOCK">Low Stock</option>
              <option value="OUT_OF_STOCK">Out of Stock</option>
            </select>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" size="sm" onClick={loadProducts} aria-label="Refresh products">
              <RefreshCw className="h-4 w-4" aria-hidden="true" />
              Refresh
            </Button>
            {addRoute && (
              <Button to={addRoute} variant="primary" size="sm">
                <PlusCircle className="h-4 w-4" aria-hidden="true" />
                Add Product
              </Button>
            )}
          </div>
        </div>
      </div>

      {actionBanner && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
          {actionBanner}
        </div>
      )}

      {error && <ErrorMessage message={error} onRetry={loadProducts} />}

      {loading ? (
        <LoadingSpinner label="Loading wholesale vegetable products..." />
      ) : products.length === 0 ? (
        <EmptyState
          icon={Package}
          title="No products matched your filters"
          description="Try clearing filters or add a new wholesale vegetable listing."
          action={
            addRoute ? (
              <Button to={addRoute} variant="primary" size="sm">
                Add Vegetable Product
              </Button>
            ) : null
          }
        />
      ) : (
        <>
          <div className="text-xs font-medium text-muted">
            Showing {products.length} product(s) (Total matched: {totalElements})
          </div>

          {/* Desktop Table */}
          <div className="hidden overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm md:block">
            <table className="min-w-full divide-y divide-gray-100 text-left text-sm">
              <thead className="bg-mint-bg/60 text-xs font-semibold uppercase tracking-wider text-muted">
                <tr>
                  <th className="px-4 py-3">Vegetable</th>
                  <th className="px-4 py-3">SKU</th>
                  <th className="px-4 py-3">Category</th>
                  {isAdmin && <th className="px-4 py-3">Supplier</th>}
                  <th className="px-4 py-3">Selling Price</th>
                  <th className="px-4 py-3">Available Stock</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {products.map((product) => {
                  const primaryImg =
                    product.images?.find((i) => i.primary)?.imageUrl || product.images?.[0]?.imageUrl;
                  return (
                    <tr key={product.id} className="hover:bg-surface/60">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-3">
                          <img
                            src={getProductImageSrc(primaryImg)}
                            alt={product.name}
                            onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
                            className="h-11 w-11 rounded-xl border border-gray-100 object-cover"
                          />
                          <div>
                            <div className="font-semibold text-dark">{product.name}</div>
                            <div className="text-xs text-muted">
                              MOQ: {formatQuantity(product.minimumOrderQuantity, product.baseUnit)}
                              {product.hasPendingReapproval && (
                                <span className="ml-2 rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-bold text-amber-800">
                                  Reapproval Pending
                                </span>
                              )}
                            </div>
                          </div>
                        </div>
                      </td>
                      <td className="px-4 py-3 font-mono text-xs font-semibold text-dark">
                        {product.sku}
                      </td>
                      <td className="px-4 py-3 text-dark">{product.categoryName}</td>
                      {isAdmin && <td className="px-4 py-3 text-muted">{product.supplierName}</td>}
                      <td className="px-4 py-3 font-semibold text-primary">
                        {formatCurrency(product.basePrice)}/{formatUnitLabel(product.baseUnit)}
                      </td>
                      <td className="px-4 py-3">
                        <div className="font-semibold text-dark">
                          {formatQuantity(product.sellableStock, product.baseUnit)}
                        </div>
                        <StockLevelBadge
                          sellableStock={product.sellableStock}
                          lowStock={product.lowStock}
                          outOfStock={product.outOfStock}
                        />
                      </td>
                      <td className="px-4 py-3">
                        <ProductStatusBadge status={product.productStatus} />
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap items-center justify-end gap-1.5">
                          <button
                            type="button"
                            onClick={() => setInspectTarget(product)}
                            title="View Details"
                            className="rounded-lg border border-gray-200 p-1.5 text-dark hover:bg-mint-bg cursor-pointer"
                          >
                            <Eye className="h-4 w-4" aria-hidden="true" />
                          </button>

                          {editRouteBuilder && product.productStatus !== 'ARCHIVED' && (
                            <Link
                              to={editRouteBuilder(product.id)}
                              title="Edit Product"
                              className="rounded-lg border border-gray-200 p-1.5 text-dark hover:bg-mint-bg"
                            >
                              <Edit3 className="h-4 w-4" aria-hidden="true" />
                            </Link>
                          )}

                          {!isAdmin &&
                            (product.productStatus === 'DRAFT' || product.productStatus === 'REJECTED') && (
                              <button
                                type="button"
                                disabled={processingId === product.id}
                                onClick={() =>
                                  runAction(
                                    () => inventoryService.submitProductForApproval(product.id),
                                    `Submitted '${product.name}' for administrator approval.`,
                                    product.id
                                  )
                                }
                                title="Submit for Approval"
                                className="rounded-lg bg-primary px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-primary-dark cursor-pointer"
                              >
                                <Send className="inline h-3.5 w-3.5 mr-1" aria-hidden="true" />
                                Submit
                              </button>
                            )}

                          {isAdmin &&
                            (product.productStatus === 'PENDING_APPROVAL' || product.hasPendingReapproval) && (
                              <>
                                <button
                                  type="button"
                                  disabled={processingId === product.id}
                                  onClick={() =>
                                    runAction(
                                      () =>
                                        inventoryService.approveProduct(product.id, {
                                          reason: 'Approved via product management',
                                          activateOnApproval: true,
                                        }),
                                      `Approved and activated '${product.name}'.`,
                                      product.id
                                    )
                                  }
                                  className="rounded-lg bg-emerald-600 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700 cursor-pointer"
                                >
                                  <Check className="inline h-3.5 w-3.5 mr-1" aria-hidden="true" />
                                  Approve
                                </button>
                                <button
                                  type="button"
                                  disabled={processingId === product.id}
                                  onClick={() => {
                                    setRejectModal(product);
                                    setRejectReason('');
                                  }}
                                  className="rounded-lg bg-red-600 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-red-700 cursor-pointer"
                                >
                                  <X className="inline h-3.5 w-3.5 mr-1" aria-hidden="true" />
                                  Reject
                                </button>
                              </>
                            )}

                          {(product.productStatus === 'ACTIVE' || product.productStatus === 'INACTIVE' || product.productStatus === 'APPROVED') && (
                            <button
                              type="button"
                              disabled={processingId === product.id}
                              onClick={() => {
                                const nextStatus =
                                  product.productStatus === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
                                setConfirmState({
                                  title: `${nextStatus === 'ACTIVE' ? 'Activate' : 'Deactivate'} Product`,
                                  message: `Set '${product.name}' status to ${nextStatus}?`,
                                  onConfirm: () =>
                                    runAction(
                                      () => inventoryService.updateProductStatus(scope, product.id, nextStatus),
                                      `Updated '${product.name}' to ${nextStatus}.`,
                                      product.id
                                    ),
                                });
                              }}
                              title={product.productStatus === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                              className="rounded-lg border border-gray-200 p-1.5 text-dark hover:bg-amber-50 cursor-pointer"
                            >
                              <Power className="h-4 w-4" aria-hidden="true" />
                            </button>
                          )}

                          {product.productStatus !== 'ARCHIVED' && (
                            <button
                              type="button"
                              disabled={processingId === product.id}
                              onClick={() =>
                                setConfirmState({
                                  title: 'Archive Product',
                                  message: `Archive '${product.name}'? Historical batches, movements, and price history are preserved.`,
                                  danger: true,
                                  onConfirm: () =>
                                    runAction(
                                      () =>
                                        inventoryService.updateProductStatus(
                                          scope,
                                          product.id,
                                          'ARCHIVED',
                                          'Archived by authorized user'
                                        ),
                                      `Archived '${product.name}'.`,
                                      product.id
                                    ),
                                })
                              }
                              title="Archive Product"
                              className="rounded-lg border border-gray-200 p-1.5 text-danger hover:bg-red-50 cursor-pointer"
                            >
                              <Archive className="h-4 w-4" aria-hidden="true" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Mobile Responsive Cards */}
          <div className="grid grid-cols-1 gap-4 md:hidden">
            {products.map((product) => {
              const primaryImg =
                product.images?.find((i) => i.primary)?.imageUrl || product.images?.[0]?.imageUrl;
              return (
                <div
                  key={product.id}
                  className="space-y-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm"
                >
                  <div className="flex items-start gap-3">
                    <img
                      src={getProductImageSrc(primaryImg)}
                      alt={product.name}
                      onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
                      className="h-14 w-14 rounded-xl object-cover"
                    />
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center justify-between gap-2">
                        <h3 className="truncate font-bold text-dark">{product.name}</h3>
                        <ProductStatusBadge status={product.productStatus} />
                      </div>
                      <p className="font-mono text-xs text-muted">{product.sku}</p>
                      <p className="mt-1 text-sm font-bold text-primary">
                        {formatCurrency(product.basePrice)}/{formatUnitLabel(product.baseUnit)}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center justify-between border-t border-gray-100 pt-2 text-xs">
                    <span className="text-muted">
                      Stock: <strong>{formatQuantity(product.sellableStock, product.baseUnit)}</strong>
                    </span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setInspectTarget(product)}
                        className="rounded-lg border border-gray-200 px-2.5 py-1 font-semibold text-dark"
                      >
                        View
                      </button>
                      {editRouteBuilder && product.productStatus !== 'ARCHIVED' && (
                        <Link
                          to={editRouteBuilder(product.id)}
                          className="rounded-lg border border-primary/30 px-2.5 py-1 font-semibold text-primary"
                        >
                          Edit
                        </Link>
                      )}
                    </div>
                  </div>
                </div>
              );
            })}
          </div>

          <Pagination currentPage={page} totalPages={totalPages} onPageChange={setPage} />
        </>
      )}

      {/* Inspect Product Modal */}
      <Modal
        open={Boolean(inspectTarget)}
        onClose={() => setInspectTarget(null)}
        title={inspectTarget ? `${inspectTarget.name} (${inspectTarget.sku})` : ''}
        size="lg"
      >
        {inspectTarget && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
              <div>
                <span className="text-xs text-muted">Category</span>
                <p className="font-semibold text-dark">{inspectTarget.categoryName}</p>
              </div>
              <div>
                <span className="text-xs text-muted">Supplier</span>
                <p className="font-semibold text-dark">{inspectTarget.supplierName}</p>
              </div>
              <div>
                <span className="text-xs text-muted">Quality Grade</span>
                <p className="font-semibold text-dark">{inspectTarget.qualityGrade}</p>
              </div>
              <div>
                <span className="text-xs text-muted">Selling Price</span>
                <p className="font-semibold text-primary">
                  {formatCurrency(inspectTarget.basePrice)}/{formatUnitLabel(inspectTarget.baseUnit)}
                </p>
              </div>
              <div>
                <span className="text-xs text-muted">MOQ / Increment</span>
                <p className="font-semibold text-dark">
                  {inspectTarget.minimumOrderQuantity} / {inspectTarget.quantityIncrement}{' '}
                  {formatUnitLabel(inspectTarget.baseUnit)}
                </p>
              </div>
              <div>
                <span className="text-xs text-muted">Low-Stock Threshold</span>
                <p className="font-semibold text-dark">
                  {inspectTarget.lowStockThreshold} {formatUnitLabel(inspectTarget.baseUnit)}
                </p>
              </div>
            </div>

            {inspectTarget.rejectionReason && (
              <div className="rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-800">
                <strong>Rejection / Review Feedback:</strong> {inspectTarget.rejectionReason}
              </div>
            )}

            {inspectTarget.approvals?.length > 0 && (
              <div>
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-muted">
                  Approval &amp; Review History
                </h4>
                <div className="space-y-1.5">
                  {inspectTarget.approvals.map((a) => (
                    <div key={a.id} className="rounded-lg border border-gray-100 bg-surface px-3 py-2 text-xs">
                      <strong>{a.action}</strong> ({a.previousStatus || '-'} → {a.newStatus}) by{' '}
                      {a.reviewedByName} — {a.comments}
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Reject Reason Modal */}
      <Modal
        open={Boolean(rejectModal)}
        onClose={() => setRejectModal(null)}
        title={rejectModal ? `Reject Product: ${rejectModal.name}` : 'Reject Product'}
      >
        <div className="space-y-4">
          <p className="text-sm text-muted">
            Provide clear feedback so the supplier can revise and resubmit the product.
          </p>
          <textarea
            rows={3}
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            placeholder="e.g., Missing harvest grade details or unrealistic pricing..."
            className="w-full rounded-xl border border-gray-200 p-3 text-sm focus:border-primary focus:outline-none"
          />
          <div className="flex justify-end gap-2">
            <Button variant="ghost" size="sm" onClick={() => setRejectModal(null)}>
              Cancel
            </Button>
            <Button
              variant="danger"
              size="sm"
              disabled={!rejectReason.trim()}
              onClick={handleRejectSubmit}
            >
              Confirm Rejection
            </Button>
          </div>
        </div>
      </Modal>

      <ConfirmDialog
        open={Boolean(confirmState)}
        title={confirmState?.title || ''}
        message={confirmState?.message || ''}
        variant={confirmState?.danger ? 'danger' : 'primary'}
        onCancel={() => setConfirmState(null)}
        onConfirm={confirmState?.onConfirm}
      />
    </div>
  );
}
