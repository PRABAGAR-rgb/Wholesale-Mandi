import { useCallback, useEffect, useState } from 'react';
import { Edit3, FolderTree, Plus, Power, Trash2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import EmptyState from '../../components/common/EmptyState';
import ErrorMessage from '../../components/common/ErrorMessage';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import Modal from '../../components/common/Modal';
import { useAuth } from '../../hooks/useAuth';
import {
  createAdminCategory,
  deleteAdminCategory,
  getAdminCategories,
  updateAdminCategory,
  updateAdminCategoryStatus,
} from '../../services/categoryService';

export default function CategoryManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [banner, setBanner] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editTarget, setEditTarget] = useState(null);
  const [form, setForm] = useState({
    name: '',
    slug: '',
    parentId: '',
    description: '',
    imageUrl: '',
    displayOrder: '0',
    active: true,
  });
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);

  const loadCategories = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getAdminCategories();
      setCategories(data || []);
    } catch (err) {
      setError(err?.message || 'Unable to load categories.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadCategories();
  }, [loadCategories]);

  const openCreate = () => {
    setEditTarget(null);
    setForm({
      name: '',
      slug: '',
      parentId: '',
      description: '',
      imageUrl: '',
      displayOrder: String(categories.length + 1),
      active: true,
    });
    setModalOpen(true);
  };

  const openEdit = (cat) => {
    setEditTarget(cat);
    setForm({
      name: cat.name || '',
      slug: cat.slug || '',
      parentId: cat.parentId ? String(cat.parentId) : '',
      description: cat.description || '',
      imageUrl: cat.imageUrl || '',
      displayOrder: String(cat.displayOrder ?? 0),
      active: Boolean(cat.active),
    });
    setModalOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError('');
    setBanner('');
    try {
      const payload = {
        name: form.name.trim(),
        slug: form.slug.trim() || null,
        parentId: form.parentId ? Number(form.parentId) : null,
        description: form.description.trim() || null,
        imageUrl: form.imageUrl.trim() || null,
        displayOrder: Number(form.displayOrder || 0),
        active: Boolean(form.active),
      };
      if (editTarget) {
        await updateAdminCategory(editTarget.id, payload);
        setBanner(`Updated category '${payload.name}'.`);
      } else {
        await createAdminCategory(payload);
        setBanner(`Created category '${payload.name}'.`);
      }
      setModalOpen(false);
      await loadCategories();
    } catch (err) {
      setError(err?.message || 'Unable to save category.');
    } finally {
      setSaving(false);
    }
  };

  const handleToggleStatus = async (cat) => {
    setError('');
    setBanner('');
    try {
      await updateAdminCategoryStatus(cat.id, !cat.active);
      setBanner(`${!cat.active ? 'Activated' : 'Deactivated'} category '${cat.name}'.`);
      await loadCategories();
    } catch (err) {
      setError(err?.message || 'Unable to update category status.');
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setError('');
    setBanner('');
    try {
      await deleteAdminCategory(deleteTarget.id);
      setBanner(`Deleted unused category '${deleteTarget.name}'.`);
      setDeleteTarget(null);
      await loadCategories();
    } catch (err) {
      setError(err?.message || 'Unable to delete category.');
      setDeleteTarget(null);
    }
  };

  return (
    <DashboardLayout
      title="Vegetable Category Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Categories' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <p className="text-sm text-muted">
            Organize vegetable categories for suppliers and public browsing. Categories with linked products cannot be deleted.
          </p>
          <Button variant="primary" size="sm" onClick={openCreate}>
            <Plus className="h-4 w-4" /> New Category
          </Button>
        </div>

        {banner && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
            {banner}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadCategories} />}

        {loading ? (
          <LoadingSpinner label="Loading categories..." />
        ) : categories.length === 0 ? (
          <EmptyState
            icon={FolderTree}
            title="No categories found"
            description="Create the first vegetable category to organize your marketplace."
          />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-100 text-left text-sm">
              <thead className="bg-mint-bg/60 text-xs font-semibold uppercase tracking-wider text-muted">
                <tr>
                  <th className="px-4 py-3">Order</th>
                  <th className="px-4 py-3">Category</th>
                  <th className="px-4 py-3">Slug</th>
                  <th className="px-4 py-3">Parent</th>
                  <th className="px-4 py-3">Products</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {categories.map((cat) => (
                  <tr key={cat.id} className="hover:bg-surface/60">
                    <td className="px-4 py-3 font-mono text-xs">{cat.displayOrder}</td>
                    <td className="px-4 py-3 font-semibold text-dark">{cat.name}</td>
                    <td className="px-4 py-3 font-mono text-xs text-muted">{cat.slug}</td>
                    <td className="px-4 py-3 text-xs text-muted">{cat.parentName || '-'}</td>
                    <td className="px-4 py-3 text-xs">
                      <strong>{cat.totalProductCount}</strong> total ({cat.activeProductCount} active)
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                          cat.active ? 'bg-emerald-50 text-emerald-700' : 'bg-gray-100 text-gray-600'
                        }`}
                      >
                        {cat.active ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="flex items-center justify-end gap-1.5">
                        <button
                          type="button"
                          onClick={() => openEdit(cat)}
                          title="Edit Category"
                          className="rounded-lg border border-gray-200 p-1.5 text-dark hover:bg-mint-bg cursor-pointer"
                        >
                          <Edit3 className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => handleToggleStatus(cat)}
                          title={cat.active ? 'Deactivate' : 'Activate'}
                          className="rounded-lg border border-gray-200 p-1.5 text-dark hover:bg-amber-50 cursor-pointer"
                        >
                          <Power className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setDeleteTarget(cat)}
                          title="Delete Category"
                          className="rounded-lg border border-gray-200 p-1.5 text-danger hover:bg-red-50 cursor-pointer"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editTarget ? `Edit Category: ${editTarget.name}` : 'Create Vegetable Category'}
      >
        <form onSubmit={handleSave} className="space-y-4 text-sm">
          <div>
            <label className="mb-1 block text-xs font-semibold text-dark">Name *</label>
            <input
              type="text"
              required
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
              className="w-full rounded-xl border border-gray-200 px-3 py-2"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Slug (auto if blank)</label>
              <input
                type="text"
                value={form.slug}
                onChange={(e) => setForm({ ...form, slug: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Display Order</label>
              <input
                type="number"
                min="0"
                value={form.displayOrder}
                onChange={(e) => setForm({ ...form, displayOrder: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-dark">Parent Category (optional)</label>
            <select
              value={form.parentId}
              onChange={(e) => setForm({ ...form, parentId: e.target.value })}
              className="w-full rounded-xl border border-gray-200 px-3 py-2"
            >
              <option value="">None (Top-level)</option>
              {categories
                .filter((c) => !editTarget || c.id !== editTarget.id)
                .map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-dark">Description</label>
            <textarea
              rows={2}
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              className="w-full rounded-xl border border-gray-200 px-3 py-2"
            />
          </div>
          <label className="inline-flex items-center gap-2 text-xs font-semibold text-dark">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(e) => setForm({ ...form, active: e.target.checked })}
              className="h-4 w-4 accent-primary"
            />
            Active in Public Catalogue
          </label>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="ghost" size="sm" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" size="sm" loading={saving}>
              Save Category
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete Category"
        message={`Delete '${deleteTarget?.name || ''}'? Categories containing products cannot be deleted.`}
        confirmVariant="danger"
        onCancel={() => setDeleteTarget(null)}
        onConfirm={handleDelete}
      />
    </DashboardLayout>
  );
}
