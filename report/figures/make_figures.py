#!/usr/bin/env python3
"""Regenerates the two figures used by report/report.html.

Performance data is from the 2026-12-30 Linux verification recorded in
tests/TEST_RESULTS.md: Linux 6.16.8+kali-amd64, AMD Ryzen 5 PRO 3500U,
SWI-Prolog 9.2.9, OpenJDK 21.0.9-ea. Times are milliseconds; lower is better.
"""
from pathlib import Path

import matplotlib.pyplot as plt
import numpy as np

HERE = Path(__file__).resolve().parent

# ------------------------------------------------------------ architecture
# Hand-written SVG so the figure stays crisp at any print size.

architecture = """<svg xmlns="http://www.w3.org/2000/svg" width="1100" height="560" viewBox="0 0 1100 560">
  <defs>
    <marker id="arrow" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
      <path d="M0,0 L8,4 L0,8 Z" fill="#475569"/>
    </marker>
    <marker id="arrowP" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
      <path d="M0,0 L8,4 L0,8 Z" fill="#b45309"/>
    </marker>
    <marker id="arrowJ" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
      <path d="M0,0 L8,4 L0,8 Z" fill="#1d4ed8"/>
    </marker>
    <marker id="arrowD" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
      <path d="M0,0 L8,4 L0,8 Z" fill="#64748b"/>
    </marker>
    <style>
      .t  { font-family: 'DejaVu Sans', sans-serif; font-size: 13px; fill: #0f172a; }
      .b  { font-weight: bold; }
      .s  { font-size: 11px; fill: #334155; }
      .hd { font-size: 13px; font-weight: bold; }
      .line { stroke: #475569; stroke-width: 1.7; fill: none; marker-end: url(#arrow); }
      .lineP { stroke: #b45309; stroke-width: 1.7; fill: none; marker-end: url(#arrowP); }
      .lineJ { stroke: #1d4ed8; stroke-width: 1.7; fill: none; marker-end: url(#arrowJ); }
      .lineD { stroke: #64748b; stroke-width: 1.4; fill: none; stroke-dasharray: 5 4; marker-end: url(#arrowD); }
      .box { rx: 8; ry: 8; stroke-width: 1.4; }
    </style>
  </defs>
  <rect width="1100" height="560" fill="#ffffff"/>

  <!-- shared inputs -->
  <rect class="box" x="330" y="14" width="440" height="58" fill="#f1f5f9" stroke="#94a3b8"/>
  <text x="550" y="37" text-anchor="middle" class="t b">Policy file (one CSV file)</text>
  <text x="550" y="56" text-anchor="middle" class="s">users · roles · inherits · assign · permission · deny · sod · sensitive</text>

  <rect class="box" x="820" y="21" width="245" height="44" fill="#f8fafc" stroke="#94a3b8" stroke-dasharray="5 4"/>
  <text x="942" y="39" text-anchor="middle" class="s b">docs/policy-format.md</text>
  <text x="942" y="54" text-anchor="middle" class="s">shared rules &amp; validation contract</text>

  <!-- Prolog cluster -->
  <rect class="box" x="22" y="112" width="520" height="338" fill="#fffbeb" stroke="#f59e0b" stroke-dasharray="7 5"/>
  <text x="282" y="137" text-anchor="middle" class="hd" fill="#92400e">Prolog main system (declarative, SWI-Prolog)</text>

  <rect class="box" x="172" y="155" width="220" height="46" fill="#fef3c7" stroke="#d97706"/>
  <text x="282" y="174" text-anchor="middle" class="t b">policy.pl</text>
  <text x="282" y="190" text-anchor="middle" class="s">two-pass load + validation</text>

  <rect class="box" x="112" y="225" width="340" height="62" fill="#fef3c7" stroke="#d97706"/>
  <text x="282" y="245" text-anchor="middle" class="t b">access.pl</text>
  <text x="282" y="262" text-anchor="middle" class="s">tabled closure · deny overrides · time windows</text>
  <text x="282" y="277" text-anchor="middle" class="s">proof terms · shortest-chain justification · who-can</text>

  <rect class="box" x="102" y="311" width="360" height="52" fill="#fef3c7" stroke="#d97706"/>
  <text x="282" y="332" text-anchor="middle" class="t b">sod.pl · anomaly.pl · whatif.pl</text>
  <text x="282" y="349" text-anchor="middle" class="s">SoD · four anomaly checks · what-if · sensitive report</text>

  <rect class="box" x="172" y="387" width="220" height="44" fill="#fde68a" stroke="#b45309"/>
  <text x="282" y="405" text-anchor="middle" class="t b">main.pl</text>
  <text x="282" y="420" text-anchor="middle" class="s">CLI + exit codes</text>

  <path class="lineP" d="M282,201 V223"/>
  <path class="lineP" d="M282,287 V309"/>
  <path class="lineP" d="M282,363 V385"/>

  <!-- Java cluster -->
  <rect class="box" x="558" y="112" width="520" height="338" fill="#eff6ff" stroke="#60a5fa" stroke-dasharray="7 5"/>
  <text x="818" y="137" text-anchor="middle" class="hd" fill="#1e3a8a">Java comparison component (imperative, JDK 17+)</text>

  <rect class="box" x="708" y="155" width="220" height="46" fill="#dbeafe" stroke="#2563eb"/>
  <text x="818" y="174" text-anchor="middle" class="t b">PolicyLoader.java</text>
  <text x="818" y="190" text-anchor="middle" class="s">CSV parse + validation issues</text>

  <rect class="box" x="648" y="225" width="340" height="62" fill="#dbeafe" stroke="#2563eb"/>
  <text x="818" y="245" text-anchor="middle" class="t b">Policy.java · RoleGraph.java</text>
  <text x="818" y="262" text-anchor="middle" class="s">records &amp; maps · cached effective roles</text>
  <text x="818" y="277" text-anchor="middle" class="s">BFS paths · Tarjan strongly connected components</text>

  <rect class="box" x="638" y="311" width="360" height="52" fill="#dbeafe" stroke="#2563eb"/>
  <text x="818" y="332" text-anchor="middle" class="t b">AccessChecker.java · Analysis.java</text>
  <text x="818" y="349" text-anchor="middle" class="s">decisions · who-can · SoD · four anomaly checks</text>

  <rect class="box" x="708" y="387" width="220" height="44" fill="#bfdbfe" stroke="#1d4ed8"/>
  <text x="818" y="405" text-anchor="middle" class="t b">Main.java</text>
  <text x="818" y="420" text-anchor="middle" class="s">CLI + exit codes</text>

  <path class="lineJ" d="M818,201 V223"/>
  <path class="lineJ" d="M818,287 V309"/>
  <path class="lineJ" d="M818,363 V385"/>

  <!-- inputs to both systems -->
  <path class="lineD" d="M440,72 C440,110 282,110 282,153"/>
  <path class="lineD" d="M660,72 C660,110 818,110 818,153"/>
  <path class="lineD" d="M880,65 C880,105 282,90 282,153" opacity="0.55"/>
  <path class="lineD" d="M960,65 C960,105 818,95 818,153" opacity="0.55"/>

  <!-- outputs -->
  <rect class="box" x="180" y="490" width="740" height="54" fill="#f0fdf4" stroke="#16a34a"/>
  <text x="550" y="512" text-anchor="middle" class="t b">Outputs</text>
  <text x="550" y="530" text-anchor="middle" class="s">decision + justification · who-can list · SoD violations · anomalies · what-if impact and sensitive report (Prolog) · exit codes 0/1/2/3</text>

  <path class="lineP" d="M282,431 V488"/>
  <path class="lineJ" d="M818,431 V488"/>
</svg>
"""
(HERE / "architecture.svg").write_text(architecture)

# --------------------------------------------------------------- performance

labels = ["Load + validate", "Slowest access query", "who-can (5,000 users)", "anomalies (whole policy)"]
prolog = [384, 12.52, 34.63, 6456]
java = [212, 0.58, 7.69, 1188]

x = np.arange(len(labels))
width = 0.34
fig, ax = plt.subplots(figsize=(9.0, 3.7), dpi=200)
bars_p = ax.bar(x - width / 2, prolog, width, label="Prolog (SWI-Prolog 9.2.9)", color="#b45309")
bars_j = ax.bar(x + width / 2, java, width, label="Java (OpenJDK 21)", color="#1d4ed8")

ax.set_yscale("log")
ax.set_ylabel("milliseconds (log scale)", fontsize=9.5)
ax.set_title("Large policy: 5,000 users, 200 roles (lower is better)", fontsize=11, fontweight="bold", pad=12)
ax.set_xticks(x)
ax.set_xticklabels(labels, fontsize=9)
ax.tick_params(axis="y", labelsize=8.5)
ax.grid(axis="y", which="both", linestyle=":", linewidth=0.6, color="#cbd5e1")
ax.set_axisbelow(True)
ax.legend(fontsize=8.5, frameon=False, loc="upper left")
for bars in (bars_p, bars_j):
    for bar in bars:
        height = bar.get_height()
        ax.annotate(f"{height:g} ms", xy=(bar.get_x() + bar.get_width() / 2, height),
                    xytext=(0, 3), textcoords="offset points",
                    ha="center", va="bottom", fontsize=7.8, color="#334155")
ax.set_ylim(0.05, 40000)
for spine in ("top", "right"):
    ax.spines[spine].set_visible(False)
fig.tight_layout()
fig.savefig(HERE / "performance.png", bbox_inches="tight", facecolor="white")
print("Wrote", HERE / "architecture.svg")
print("Wrote", HERE / "performance.png")
