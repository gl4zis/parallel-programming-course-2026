"""Из lab3 запустить python3 report/data/plot_stage2.py. Строит CSV и графики из журнала Harness."""
import csv
import re
from pathlib import Path

import matplotlib as mpl
mpl.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.lines import Line2D

root = Path(__file__).parent
styles = {
    "100": ("Пул 100", "#2860b0", "o"),
    "200": ("Пул 200", "#be510d", "s"),
    "1000": ("Пул 1000", "#8144a6", "D"),
    "": ("CompletableFuture", "#007669", "^"),
}
columns = ("version pool margin_ms rate n p50ms p99ms maxms late_pct partial_pct answered_pct "
           "wrong orphans LIMIT req_per_search threads rssMB verdict").split()


def read_sweep(path):
    # Берём вердикт стенда. Напечатанное значение answered% уже округлено.
    for line in path.read_text().splitlines():
        if line.startswith("impl "):
            version = {"lab3.stage2.BlockingAggregator": "blocking",
                       "lab3.stage2.FutureAggregator": "future"}[line.split()[1].rstrip(",")]
            options = dict(re.findall(r"(pool|margin)=(\d+)", line))
        elif line.endswith(("HOLDS", "fails")):
            values = [version, options.get("pool", ""), options["margin"], *line.split()]
            yield dict(zip(columns, values, strict=True))


data = list(read_sweep(root / "stage2_run.txt"))
with (root / "stage2_sweep.csv").open("w", newline="") as output:
    writer = csv.DictWriter(output, columns, lineterminator="\n")
    writer.writeheader()
    writer.writerows(data)

ink = "#172c43"
plt.rcParams.update({"font.size": 11, "text.color": ink, "axes.labelcolor": ink,
                     "xtick.color": ink, "ytick.color": ink, "axes.edgecolor": "#a8b7c8",
                     "axes.spines.right": False, "axes.spines.top": False})


def draw(ax, metric, ylabel, pools, ticks, threshold=None):
    ax.set_xlabel("Поисков в секунду" if threshold else "Поисков в секунду (логарифмическая шкала)")
    ax.set_ylabel(ylabel)
    ax.set_axisbelow(True)
    ax.grid(axis="y", color="#dce4ec", linewidth=0.8)
    ax.margins(x=0.045, y=0.12)
    ax.set_xticks(ticks, [str(t) for t in ticks], fontsize=10)
    if threshold is not None:
        ax.axhline(threshold, color="#586578", linestyle="--", linewidth=1.3)

    legend = []
    for pool in pools:
        label, color, marker = styles[pool]
        rows = [r for r in data if r["pool"] == pool]
        x = [int(r["rate"]) for r in rows]
        y = [float(r[metric]) for r in rows]
        ax.plot(x, y, color=color, lw=2)
        legend.append(Line2D([], [], color=color, marker=marker, lw=2, label=label))
        for i, row in enumerate(rows):
            if threshold is None or row["verdict"] == "HOLDS":
                size = 86 if pool in ("100", "1000") else 44
                ax.scatter(x[i], y[i], marker=marker, s=size, color=color, edgecolor="white", zorder=3)
            else:
                ax.scatter(x[i], y[i], marker="x", s=80, linewidths=2, color=color, zorder=4)
    if threshold is not None:
        legend.append(Line2D([], [], color=ink, marker="x", linestyle="none", markersize=8,
                             mew=2, label="fails"))
    ax.legend(handles=legend, frameon=False, loc="lower left", bbox_to_anchor=(0, 1.015),
              ncol=len(legend), borderaxespad=0, columnspacing=1.3, handlelength=1.6)


for name, metric, label, limit in [
    ("p99", "p99ms", "p99, мс", 300),
    ("answered", "answered_pct", "Ключи с ответом OK, %", 98),
]:
    # Всплеск p99 на 300/с сжал бы весь график малых пулов в одну полосу.
    fig, (left, right) = plt.subplots(1, 2, figsize=(12, 4.1), sharey=name == "answered",
                                      layout="constrained")
    draw(left, metric, label, ["100", "200"], [25, 30, 35, 40, 50, 60, 65, 70, 75, 80], limit)
    draw(right, metric, label if name == "p99" else "", ["1000", ""],
         [25, 50, 100, 150, 200, 250, 300, 325, 350, 375, 400], limit)
    if name == "answered":
        left.set_yticks([75, 80, 85, 90, 95, 98, 100])
    fig.savefig(root / f"stage2_{name}.png", dpi=155)
    plt.close(fig)

fig, axis = plt.subplots(figsize=(12, 4.1), layout="constrained")
axis.set_xscale("log")
axis.set_ylim(0, 105)
axis.minorticks_off()
draw(axis, "partial_pct", "Поиски с UNPRICED, %", list(styles),
     [25, 30, 35, 40, 50, 60, 70, 80, 100, 150, 200, 250, 300, 350, 400])
fig.savefig(root / "stage2_pool.png", dpi=155)
