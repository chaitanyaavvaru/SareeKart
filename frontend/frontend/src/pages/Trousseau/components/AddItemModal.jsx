import { useState, useEffect } from 'react';
import { X, Search, Plus, Check, Loader2, Sparkles } from 'lucide-react';
import productService from '../../../services/productService';

export default function AddItemModal({
  isOpen,
  onClose,
  ceremonyName,
  onAddItem,
  existingProductIds = [],
}) {
  const [searchQuery, setSearchQuery] = useState('');
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(false);
  const [selectedProduct, setSelectedProduct] = useState(null);
  const [quantity, setQuantity] = useState(1);
  const [notes, setNotes] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);

  const handleClose = () => {
    setSelectedProduct(null);
    setSearchQuery('');
    setNotes('');
    setQuantity(1);
    setError(null);
    onClose();
  };

  // Fetch products on open or query change
  useEffect(() => {
    if (!isOpen) return;

    let isMounted = true;
    const fetchCatalog = async () => {
      setLoading(true);
      try {
        let res;
        if (searchQuery.trim()) {
          res = await productService.searchProducts(searchQuery.trim(), { size: 8 });
        } else {
          res = await productService.getProducts({ size: 8 });
        }
        if (isMounted) {
          const list = res?.data?.content || res?.data || [];
          setProducts(Array.isArray(list) ? list : []);
        }
      } catch {
        if (isMounted) setError('Could not load products. Please try again.');
      } finally {
        if (isMounted) setLoading(false);
      }
    };

    const debounceTimer = setTimeout(fetchCatalog, searchQuery.trim() ? 300 : 0);
    return () => {
      isMounted = false;
      clearTimeout(debounceTimer);
    };
  }, [isOpen, searchQuery]);

  if (!isOpen) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!selectedProduct) return;

    setSubmitting(true);
    setError(null);
    try {
      await onAddItem({
        productId: selectedProduct.id,
        quantity: Number(quantity) || 1,
        notes: notes.trim() || null,
      });
      handleClose();
    } catch (err) {
      setError(typeof err === 'string' ? err : err?.message || 'Failed to add saree to ceremony.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white rounded-3xl max-w-xl w-full max-h-[90vh] flex flex-col shadow-2xl border border-[#E6DFD3] overflow-hidden">
        {/* Header */}
        <div className="p-5 border-b border-[#E6DFD3] flex items-center justify-between bg-[#FAF8F5]">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-widest text-[#C89B3C]">
              Catalog Grounding
            </span>
            <h3 className="font-serif text-lg font-bold text-[#2B0F1E]">
              Pin Saree to {ceremonyName}
            </h3>
          </div>
          <button
            type="button"
            onClick={handleClose}
            className="p-2 rounded-xl text-gray-400 hover:text-gray-700 hover:bg-black/5 transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-5 space-y-4 overflow-y-auto flex-1">
          {error && (
            <div className="p-3 text-xs bg-rose-50 text-rose-700 rounded-xl border border-rose-200">
              {error}
            </div>
          )}

          {/* Search Input */}
          <div className="relative">
            <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-gray-400" />
            <input
              type="text"
              placeholder="Search by weave, fabric, or occasion (e.g. Kanchipuram, Banarasi)..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-[#E6DFD3] focus:border-[#C89B3C] focus:ring-1 focus:ring-[#C89B3C] outline-none text-xs font-medium"
            />
          </div>

          {/* Product Results */}
          <div className="space-y-2">
            <p className="text-[11px] font-bold uppercase tracking-wider text-text-muted">
              Select Saree from Catalog
            </p>

            {loading ? (
              <div className="py-8 flex items-center justify-center text-text-muted gap-2 text-xs">
                <Loader2 className="w-4 h-4 animate-spin text-[#C89B3C]" />
                Searching catalog...
              </div>
            ) : products.length === 0 ? (
              <div className="py-6 text-center text-xs text-text-muted bg-[#FAF8F5] rounded-xl">
                No sarees found matching your query.
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 max-h-56 overflow-y-auto pr-1">
                {products.map((p) => {
                  const isPinned = existingProductIds.includes(p.id);
                  const isOutOfStock = typeof p.totalStock === 'number' && p.totalStock <= 0;
                  const isDisabled = isPinned || isOutOfStock;
                  const isSelected = selectedProduct?.id === p.id;
                  const price = p.price ?? p.effectivePrice ?? p.salePrice ?? p.basePrice ?? 0;
                  const img =
                    typeof p.images?.[0] === 'string'
                      ? p.images[0]
                      : p.primaryImage?.url || p.images?.[0]?.url || p.image;

                  return (
                    <div
                      key={p.id}
                      onClick={() => !isDisabled && setSelectedProduct(p)}
                      className={`p-2.5 rounded-xl border transition-all flex items-center gap-3 ${
                        isDisabled
                          ? 'opacity-50 bg-gray-50 border-gray-200 cursor-not-allowed'
                          : isSelected
                          ? 'bg-[#FAF8F5] border-[#C89B3C] ring-1 ring-[#C89B3C] cursor-pointer'
                          : 'border-[#E6DFD3] hover:border-[#C89B3C]/50 hover:bg-[#FAF8F5]/50 cursor-pointer'
                      }`}
                    >
                      <div className="w-12 h-14 rounded-lg bg-[#E6DFD3]/40 overflow-hidden shrink-0 flex items-center justify-center text-xs">
                        {img ? (
                          <img src={img} alt={p.name} className="w-full h-full object-cover" />
                        ) : (
                          <Sparkles className="w-4 h-4 text-[#C89B3C]" />
                        )}
                      </div>

                      <div className="min-w-0 flex-1">
                        <p className="font-serif text-xs font-semibold text-[#22181C] truncate">
                          {p.name}
                        </p>
                        <p className="text-xs font-bold text-[#2B0F1E]">
                          ₹{Number(price).toLocaleString('en-IN')}
                        </p>
                        {isPinned && (
                          <span className="text-[10px] text-gray-400 font-medium">Already added</span>
                        )}
                        {!isPinned && isOutOfStock && (
                          <span className="text-[10px] text-rose-500 font-medium">Out of stock</span>
                        )}
                      </div>

                      {isSelected && (
                        <div className="w-6 h-6 rounded-full bg-[#C89B3C] text-white flex items-center justify-center shrink-0">
                          <Check className="w-3.5 h-3.5" />
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* Saree Details Form (notes + quantity) */}
          {selectedProduct && (
            <div className="space-y-3 pt-3 border-t border-[#E6DFD3] bg-[#FAF8F5] p-3.5 rounded-2xl">
              <div className="flex items-center justify-between text-xs">
                <span className="font-semibold text-[#2B0F1E]">Selected: {selectedProduct.name}</span>
                <div className="flex items-center gap-2">
                  <label htmlFor="quantity" className="text-text-muted">Qty:</label>
                  <input
                    id="quantity"
                    type="number"
                    min="1"
                    max="10"
                    value={quantity}
                    onChange={(e) => setQuantity(e.target.value)}
                    className="w-14 px-2 py-1 rounded-lg border border-[#E6DFD3] text-center text-xs font-semibold"
                  />
                </div>
              </div>

              <div>
                <label className="block text-[11px] font-bold uppercase tracking-wider text-text-muted mb-1">
                  Stylist / Ceremony Notes (Optional)
                </label>
                <input
                  type="text"
                  placeholder="e.g. For morning muhurtham; pair with temple gold jewellery"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-[#E6DFD3] text-xs outline-none focus:border-[#C89B3C]"
                />
              </div>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="p-4 border-t border-[#E6DFD3] bg-[#FAF8F5] flex items-center justify-end gap-3">
          <button
            type="button"
            onClick={handleClose}
            className="px-4 py-2 rounded-xl text-xs font-semibold text-gray-600 hover:text-gray-900 transition-colors"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={!selectedProduct || submitting}
            onClick={handleSubmit}
            className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl text-xs font-bold uppercase tracking-wider bg-[#2B0F1E] text-white hover:bg-[#3D142A] transition-colors disabled:opacity-40 cursor-pointer"
          >
            {submitting ? (
              <Loader2 className="w-4 h-4 animate-spin text-[#C89B3C]" />
            ) : (
              <Plus className="w-4 h-4 text-[#C89B3C]" />
            )}
            <span>Pin Saree</span>
          </button>
        </div>
      </div>
    </div>
  );
}
