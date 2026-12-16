import { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search, Loader2, ArrowRight, Sparkles } from 'lucide-react';
import { motion, AnimatePresence } from 'framer-motion';
import api from '../api/axiosConfig';
import SafeImage from './common/SafeImage';

export default function SearchBar({ placeholder = "Search sarees..." }) {
  const [query, setQuery] = useState('');
  const [suggestions, setSuggestions] = useState([]);
  const [loading, setLoading] = useState(false);
  const [isOpen, setIsOpen] = useState(false);
  const [activeIndex, setActiveIndex] = useState(-1);
  
  const containerRef = useRef(null);
  const navigate = useNavigate();

  const handleQueryChange = (e) => {
    const val = e.target.value;
    setQuery(val);
    if (val.trim().length < 2) {
      setSuggestions([]);
      setIsOpen(false);
    }
  };

  // Debounced autocomplete API query
  useEffect(() => {
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      return;
    }

    const timer = setTimeout(async () => {
      try {
        setLoading(true);
        const res = await api.get('/products/search', {
          params: { q: trimmed, page: 0, size: 5 }
        });
        const items = res.data?.data?.content || [];
        setSuggestions(items);
        setIsOpen(true);
        setActiveIndex(-1);
      } catch (err) {
        console.error('Search autocomplete failed:', err);
        setSuggestions([]);
      } finally {
        setLoading(false);
      }
    }, 250);

    return () => clearTimeout(timer);
  }, [query]);

  // Click outside listener
  useEffect(() => {
    const handleClickOutside = (e) => {
      if (containerRef.current && !containerRef.current.contains(e.target)) {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleSelectProduct = (product) => {
    setIsOpen(false);
    setQuery('');
    navigate(`/products/${product.id}`);
  };

  const handleSearchSubmit = (e) => {
    if (e) e.preventDefault();
    if (activeIndex >= 0 && suggestions[activeIndex]) {
      handleSelectProduct(suggestions[activeIndex]);
      return;
    }
    if (query.trim()) {
      setIsOpen(false);
      navigate(`/products?search=${encodeURIComponent(query.trim())}`);
    }
  };

  const handleKeyDown = (e) => {
    if (!isOpen || suggestions.length === 0) return;

    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setActiveIndex(prev => (prev < suggestions.length - 1 ? prev + 1 : 0));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setActiveIndex(prev => (prev > 0 ? prev - 1 : suggestions.length - 1));
    } else if (e.key === 'Escape') {
      setIsOpen(false);
    }
  };

  const formatPrice = (val) => {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR',
      maximumFractionDigits: 0
    }).format(val);
  };

  return (
    <div ref={containerRef} className="relative w-full max-w-[240px] sm:max-w-[280px]">
      <form onSubmit={handleSearchSubmit} className="relative flex items-center bg-white/10 focus-within:bg-white border border-white/20 focus-within:border-[#C89B3C] text-white focus-within:text-text-primary rounded-full px-4 py-1.5 transition-all w-full shadow-xs">
        <input
          type="text"
          placeholder={placeholder}
          value={query}
          onFocus={() => query.trim().length >= 2 && setIsOpen(true)}
          onChange={handleQueryChange}
          onKeyDown={handleKeyDown}
          className="bg-transparent border-none outline-none text-xs w-full pr-6 placeholder-white/60 focus-within:placeholder-gray-400 font-sans"
        />
        <button type="submit" className="absolute right-3 p-0.5 hover:text-[#C89B3C] transition-colors focus:outline-none cursor-pointer">
          {loading ? (
            <Loader2 className="w-4 h-4 animate-spin text-[#C89B3C]" />
          ) : (
            <Search className="w-4 h-4" />
          )}
        </button>
      </form>

      {/* Autocomplete Dropdown Popover */}
      <AnimatePresence>
        {isOpen && query.trim().length >= 2 && (
          <motion.div
            initial={{ opacity: 0, y: 8, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 8, scale: 0.98 }}
            transition={{ duration: 0.18 }}
            className="absolute top-full right-0 sm:left-0 sm:right-auto mt-2 w-80 sm:w-96 bg-[#FDFBF7] text-[#22181C] rounded-2xl shadow-luxury border border-[#E6DFD3] p-2 z-50 overflow-hidden"
          >
            <div className="flex items-center justify-between px-3 py-2 border-b border-[#E6DFD3]/60 text-[10px] uppercase font-bold tracking-widest text-[#C89B3C]">
              <span className="flex items-center gap-1.5"><Sparkles className="w-3 h-3" /> Quick Results</span>
              <span>{suggestions.length} items</span>
            </div>

            {loading && suggestions.length === 0 ? (
              <div className="py-6 text-center text-xs text-text-muted flex items-center justify-center gap-2">
                <Loader2 className="w-4 h-4 animate-spin text-[#C89B3C]" /> Searching handloom sarees...
              </div>
            ) : suggestions.length === 0 ? (
              <div className="py-6 text-center text-xs text-text-muted">
                No sarees found matching "<span className="font-semibold text-text-primary">{query}</span>"
              </div>
            ) : (
              <div className="divide-y divide-[#E6DFD3]/40 max-h-80 overflow-y-auto">
                {suggestions.map((product, idx) => {
                  const isSelected = activeIndex === idx;
                  const price = product.salePrice != null && product.salePrice < product.basePrice 
                    ? product.salePrice 
                    : product.basePrice;
                  
                  return (
                    <div
                      key={product.id}
                      onClick={() => handleSelectProduct(product)}
                      onMouseEnter={() => setActiveIndex(idx)}
                      className={`flex items-center gap-3 p-2.5 rounded-xl cursor-pointer transition-colors ${
                        isSelected ? 'bg-[#F4EBE1]' : 'hover:bg-[#F9F6F1]'
                      }`}
                    >
                      <div className="w-11 h-14 rounded-lg bg-white border border-[#E6DFD3] overflow-hidden flex-shrink-0 shadow-xs">
                        <SafeImage
                          src={product.primaryImage?.imageUrl || product.imageUrl}
                          alt={product.name}
                          className="w-full h-full object-cover"
                        />
                      </div>
                      <div className="flex-1 min-w-0 text-left">
                        <h4 className="text-xs font-bold text-[#2B0F1E] truncate font-serif">{product.name}</h4>
                        <div className="flex items-center gap-2 mt-0.5">
                          {product.fabric && (
                            <span className="text-[10px] font-semibold text-text-secondary bg-[#FAF8F5] px-2 py-0.5 rounded border border-[#E6DFD3]">
                              {product.fabric}
                            </span>
                          )}
                          {product.categoryName && (
                            <span className="text-[10px] text-text-muted truncate">
                              {product.categoryName}
                            </span>
                          )}
                        </div>
                        <p className="text-xs font-bold text-[#C89B3C] mt-1">
                          {formatPrice(price)}
                        </p>
                      </div>
                    </div>
                  );
                })}

                <button
                  type="button"
                  onClick={handleSearchSubmit}
                  className="w-full px-3 py-2.5 text-xs font-bold text-[#2B0F1E] hover:text-[#C89B3C] bg-[#FAF8F5] hover:bg-[#F4EBE1] rounded-xl flex items-center justify-center gap-1.5 transition-colors cursor-pointer mt-1"
                >
                  View all results for "{query}" <ArrowRight className="w-3.5 h-3.5" />
                </button>
              </div>
            )}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
