import { Check } from 'lucide-react';

const STEPS = ['Chọn chuyến', 'Chọn ghế', 'Hành khách và thanh toán'];

/** Tiến trình đặt vé. `current` tính từ 0. */
export default function BookingSteps({ current }) {
  return (
    <ol className="booking-steps" aria-label="Tiến trình đặt vé">
      {STEPS.map((label, index) => {
        const done = index < current;
        const isCurrent = index === current;
        return (
          <li
            key={label}
            className={`booking-step${done ? ' done' : ''}${isCurrent ? ' current' : ''}`}
            aria-current={isCurrent ? 'step' : undefined}
          >
            <span className="booking-step-num mono" aria-hidden="true">
              {done ? <Check size={12} strokeWidth={2} /> : index + 1}
            </span>
            {label}
          </li>
        );
      })}
    </ol>
  );
}
