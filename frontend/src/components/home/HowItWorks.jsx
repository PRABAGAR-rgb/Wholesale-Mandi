import { HOW_IT_WORKS_STEPS } from '../../constants';

export default function HowItWorks() {
  return (
    <section className="border-y border-gray-100 bg-white py-12" aria-labelledby="how-heading">
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div className="text-center">
          <span className="text-xs font-bold uppercase tracking-wider text-primary">
            Simple Procurement Flow
          </span>
          <h2 id="how-heading" className="mt-1 font-display text-2xl font-bold text-dark sm:text-3xl">
            How It Works
          </h2>
        </div>

        <div className="mt-8 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
          {HOW_IT_WORKS_STEPS.map((item) => (
            <div
              key={item.step}
              className="rounded-2xl border border-emerald-100 bg-mint-bg/50 p-6"
            >
              <span className="inline-flex h-9 w-9 items-center justify-center rounded-xl bg-primary font-display text-sm font-bold text-white">
                {item.step}
              </span>
              <h3 className="mt-4 font-display text-base font-bold text-dark">{item.title}</h3>
              <p className="mt-1.5 text-sm text-muted">{item.description}</p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
