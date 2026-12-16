"""Из lab4 запустить python3 report/plot.py. Требуется Matplotlib."""
import csv
from pathlib import Path
from statistics import mean, stdev

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

DATA = Path(__file__).resolve().parent / "data"
PARTITIONS = (1, 2, 4, 8, 16)
BLUE, ORANGE, GREEN = "#0072B2", "#D55E00", "#009E73"
INK = "#172c43"
plt.rcParams.update({
    "font.size": 10, "text.color": INK, "axes.labelcolor": INK,
    "xtick.color": INK, "ytick.color": INK, "axes.edgecolor": "#a8b7c8",
    "axes.spines.right": False, "axes.spines.top": False,
})

with (DATA / "runs.csv").open(encoding="utf-8", newline="") as source:
    rows = list(csv.DictReader(source))


def samples(level, p):
    group = [r for r in rows if int(r["level"]) == level and int(r["partitions"]) == p]
    if len(group) != len({r["run"] for r in group}) or len(group) != (5 if level < 3 else 1):
        raise ValueError(f"Проверьте повторы для уровня {level}, P = {p}")
    return group


def chart(title, subtitle, ylabel):
    fig, ax = plt.subplots(figsize=(7.1, 4.3), layout="constrained")
    ax.set_title(title, loc="left", fontweight="bold", pad=28)
    ax.text(0, 1.035, subtitle, transform=ax.transAxes, fontsize=9, color="#405871")
    ax.set_ylabel(ylabel)
    ax.set_axisbelow(True)
    ax.grid(axis="y", color="#dce4ec", linewidth=0.8)
    return fig, ax


fig, ax = chart("Время работы при разном числе партиций",
                "4 Map-воркера  ·  среднее ± 1 выборочное стандартное отклонение  ·  5 запусков",
                "Время работы Java-процесса, мс")
for level, label, color, marker in [
    (1, "Уровень 1, без Combiner", BLUE, "o"),
    (2, "Уровень 2, с Combiner", ORANGE, "s"),
]:
    times = [[float(r["elapsed_ms"]) for r in samples(level, p)] for p in PARTITIONS]
    means = [mean(t) for t in times]
    deviations = [stdev(t) for t in times]
    for p, avg, sd in zip(PARTITIONS, means, deviations):
        print(f"Уровень {level}, P = {p:2d}   {avg:.1f} ± {sd:.1f} мс")
    ax.errorbar(PARTITIONS, means, yerr=deviations, color=color, label=label,
                marker=marker, markersize=6, linewidth=2, capsize=5, elinewidth=1.4)
ax.set_xscale("log", base=2)
ax.set_xticks(PARTITIONS, labels=PARTITIONS)
ax.set_xlabel("Число партиций P")
ax.set_ylim(0, ax.get_ylim()[1] * 1.25)
ax.legend(loc="upper center", ncol=2, frameon=False, fontsize=9)
fig.savefig(DATA / "scaling.png", dpi=200)
plt.close(fig)

fig, ax = chart("Записи в журнале shuffle за один запуск",
                "4 партиции  ·  точные значения  ·  по 5 запусков на уровнях 1 и 2, один на уровне 4",
                "Число записей")
counts = []
for level in (1, 2, 4):
    # При одном seed счётчик каждого уровня должен совпасть во всех повторах.
    count, = {int(r["shuffle"]) for r in samples(level, 4)}
    counts.append(count)
labels = [f"{n:,}".replace(",", " ") for n in counts]
labels[2] += f"\n({counts[2] - counts[1]:+d} к уровню 2)"
bars = ax.bar(["Уровень 1\nБез Combiner", "Уровень 2\nС Combiner", "Уровень 4\nС повторами"],
              counts, color=[BLUE, ORANGE, GREEN], width=0.58)
ax.bar_label(bars, labels=labels, padding=5, fontweight="bold", fontsize=9)
ax.set_ylim(0, max(counts) * 1.15)
ax.yaxis.set_major_formatter(lambda y, _: f"{y:,.0f}".replace(",", " "))
fig.savefig(DATA / "shuffle.png", dpi=200)
plt.close(fig)
