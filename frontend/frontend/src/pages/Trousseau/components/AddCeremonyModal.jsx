import { useState } from 'react';
import { X, Plus, Loader2 } from 'lucide-react';

const CEREMONY_TYPES = [
  { value: 'WEDDING', label: 'Wedding (Muhurtham)' },
  { value: 'ENGAGEMENT', label: 'Engagement / Roka' },
  { value: 'HALDI', label: 'Haldi' },
  { value: 'MEHNDI', label: 'Mehndi & Sangeet' },
  { value: 'RECEPTION', label: 'Reception' },
  { value: 'OTHER', label: 'Other Pooja / Event' },
];

export default function AddCeremonyModal({ isOpen, onClose, onAddCeremony }) {
  const [name, setName] = useState('');
  const [ceremonyType, setCeremonyType] = useState('WEDDING');
  const [ceremonyDate, setCeremonyDate] = useState('');
  const [notes, setNotes] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);

  if (!isOpen) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!name.trim()) {
      setError('Please enter a ceremony name.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await onAddCeremony({
        name: name.trim(),
        ceremonyType,
        ceremonyDate: ceremonyDate || null,
        notes: notes.trim() || null,
      });
      setName('');
      setCeremonyDate('');
      setNotes('');
      onClose();
    } catch (err) {
      setError(typeof err === 'string' ? err : err?.message || 'Failed to add ceremony.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white rounded-3xl max-w-md w-full shadow-2xl border border-[#E6DFD3] overflow-hidden">
        {/* Header */}
        <div className="p-5 border-b border-[#E6DFD3] flex items-center justify-between bg-[#FAF8F5]">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-widest text-[#C89B3C]">
              Wedding Milestone
            </span>
            <h3 className="font-serif text-lg font-bold text-[#2B0F1E]">
              Add Wedding Ceremony
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-2 rounded-xl text-gray-400 hover:text-gray-700 hover:bg-black/5 transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="p-5 space-y-4">
          {error && (
            <div className="p-3 text-xs bg-rose-50 text-rose-700 rounded-xl border border-rose-200">
              {error}
            </div>
          )}

          <div>
            <label className="block text-[11px] font-bold uppercase tracking-wider text-text-muted mb-1">
              Ceremony Name *
            </label>
            <input
              type="text"
              required
              placeholder="e.g. Traditional Muhurtham, Haldi Brunch"
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-[#E6DFD3] focus:border-[#C89B3C] outline-none text-xs font-medium"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-[11px] font-bold uppercase tracking-wider text-text-muted mb-1">
                Ceremony Type
              </label>
              <select
                value={ceremonyType}
                onChange={(e) => setCeremonyType(e.target.value)}
                className="w-full px-3 py-2.5 rounded-xl border border-[#E6DFD3] focus:border-[#C89B3C] outline-none text-xs font-medium bg-white"
              >
                {CEREMONY_TYPES.map((t) => (
                  <option key={t.value} value={t.value}>
                    {t.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-[11px] font-bold uppercase tracking-wider text-text-muted mb-1">
                Date (Optional)
              </label>
              <input
                type="date"
                value={ceremonyDate}
                onChange={(e) => setCeremonyDate(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-[#E6DFD3] focus:border-[#C89B3C] outline-none text-xs font-medium"
              />
            </div>
          </div>

          <div>
            <label className="block text-[11px] font-bold uppercase tracking-wider text-text-muted mb-1">
              Notes or Theme (Optional)
            </label>
            <textarea
              rows={2}
              placeholder="e.g. Yellow & gold dress code; contrast blouse preferred"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              className="w-full px-3.5 py-2 rounded-xl border border-[#E6DFD3] focus:border-[#C89B3C] outline-none text-xs font-medium resize-none"
            />
          </div>

          {/* Footer Buttons */}
          <div className="pt-3 border-t border-[#E6DFD3] flex items-center justify-end gap-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-xs font-semibold text-gray-600 hover:text-gray-900 transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl text-xs font-bold uppercase tracking-wider bg-[#2B0F1E] text-white hover:bg-[#3D142A] transition-colors disabled:opacity-50 cursor-pointer"
            >
              {submitting ? (
                <Loader2 className="w-4 h-4 animate-spin text-[#C89B3C]" />
              ) : (
                <Plus className="w-4 h-4 text-[#C89B3C]" />
              )}
              <span>Create Ceremony</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
