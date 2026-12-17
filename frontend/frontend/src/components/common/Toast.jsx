import { useState, useEffect, useRef, useCallback } from 'react';
import { X, CheckCircle, AlertCircle, AlertTriangle, Info } from 'lucide-react';

const ICONS = {
  success: CheckCircle,
  error: AlertCircle,
  warning: AlertTriangle,
  info: Info,
};

const STYLES = {
  success: 'bg-green-50 border-green-200 text-green-800',
  error: 'bg-red-50 border-red-200 text-red-800',
  warning: 'bg-yellow-50 border-yellow-200 text-yellow-800',
  info: 'bg-blue-50 border-blue-200 text-blue-800',
};

/**
 * Accessible toast notification component.
 */
export default function Toast({
  message,
  type = 'info',
  duration = 4000,
  onClose,
  floating = true,
}) {
  const [isVisible, setIsVisible] = useState(true);
  const closeTimerRef = useRef(null);
  const normalizedType = ICONS[type] ? type : 'info';
  const Icon = ICONS[normalizedType];
  const isAssertive = normalizedType === 'error' || normalizedType === 'warning';

  const triggerClose = useCallback(() => {
    setIsVisible(false);
    if (closeTimerRef.current) clearTimeout(closeTimerRef.current);
    closeTimerRef.current = setTimeout(() => {
      onClose?.();
    }, 300);
  }, [onClose]);

  useEffect(() => {
    const autoDismissTimer = setTimeout(triggerClose, duration);
    return () => {
      clearTimeout(autoDismissTimer);
      if (closeTimerRef.current) clearTimeout(closeTimerRef.current);
    };
  }, [duration, triggerClose]);

  return (
    <div
      role={isAssertive ? 'alert' : 'status'}
      aria-live={isAssertive ? 'assertive' : 'polite'}
      className={`${
        floating ? 'fixed top-4 right-4 z-[200]' : 'pointer-events-auto'
      } flex items-center gap-3 px-4 py-3 rounded-lg border shadow-lg transition-all duration-300 ${
        isVisible ? 'opacity-100 translate-x-0' : 'opacity-0 translate-x-full'
      } ${STYLES[normalizedType]}`}
    >
      <Icon className="w-5 h-5 shrink-0" />
      <p className="text-sm font-medium flex-1">{message}</p>
      <button
        type="button"
        aria-label="Dismiss notification"
        onClick={triggerClose}
        className="ml-2 p-1 hover:bg-black/5 rounded-full transition-colors cursor-pointer"
      >
        <X className="w-4 h-4" />
      </button>
    </div>
  );
}
