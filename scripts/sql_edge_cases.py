"""Small, valid databases that isolate the individual rules of each SQL question."""


def edge_cases(spec):
    paper, _, _, _, _, places, kinds, _, high, mid, cutoff = spec

    def person(id, name="Uma Roy", proof="PAN", year=2024, phone="91234567"):
        return [id, name, year, proof, phone]

    def site(id="S", capacity=mid, opened="2020-01-01", city="Pune"):
        return [id, places[0], city, capacity, opened]

    def unit(id="U", venue="S", owner="A", quantity=3, rate=cutoff, kind=None):
        return [venue, id, kind or kinds[0], quantity, rate, owner]

    def pay(id="P", amount=10, date="2024-01-01", venue="S", allocation="U"):
        return [id, venue, allocation, amount, date]

    def db(people=(), sites=(), units=(), payments=()):
        # Fill in ordinary parents while preserving explicitly specified edge values.
        owners = {row[0]: row for row in people}
        venues = {row[0]: row for row in sites}
        for row in units:
            venues.setdefault(row[0], site(row[0]))
            owners.setdefault(row[5], person(row[5], name="Owner "+row[5]))
        return [list(owners.values()), list(venues.values()), list(units), list(payments)]

    def registrations(*rows):
        return db(people=rows)

    identities = [
        ("empty registry", db()), ("one registration", registrations(person("X"))),
        ("shared proof only", registrations(person("X"),person("Y","Kai"))),
        ("shared name only", registrations(person("X"),person("Y",proof="Passport"))),
        ("exact pair", registrations(person("X"),person("Y"))),
        ("three identical identities", registrations(person("X"),person("Y"),person("Z"))),
        ("one different proof among three", registrations(person("X"),person("Y"),person("Z",proof="ID"))),
        ("three different proofs", registrations(person("X",proof="ID"),person("Y"),person("Z",proof="Passport"))),
        ("multiple distinct shared names", registrations(person("X"),person("Y"),person("Z","Kim"),person("W","Kim","ID"))),
        ("case-sensitive names", registrations(person("X","Kai"),person("Y","kai"),person("Z","Kai"))),
        ("different years and phones", registrations(person("X",year=2015),person("Y",year=2026,phone="81001000"))),
        ("unallocated names still count", db(people=[person("X","D'Silva"),person("Y","D'Silva")],units=[unit(owner="X")])),
    ]

    bands = [("no classified records", db())]
    if paper == "festival":
        for n in [1,2,3,4,5,6,7,40]:
            bands.append((f"area {n}",db(units=[unit(quantity=n)])))
        bands.append(("same local id in different bands",db(units=[unit(quantity=3),unit(venue="T",quantity=6)])))
    else:
        for n in [0,mid-2,mid-1,mid,mid+1,high-1,high,high+1,high*4]:
            bands.append((f"capacity {n}",db(sites=[site(capacity=n)])))
    bands.append(("duplicate measures on different records",db(sites=[site("T"),site("S")],units=[unit("X"),unit("Y")])))

    rates=[("no allocations",db())]
    if paper == "marina":
        for n in [1,2,3,4,12]:
            rates.append((f"lease length {n}",db(units=[unit(quantity=n)])))
        for rate in [10.49,10.50,10.51,10.125]:
            rates.append((f"round completed tariff {rate}",db(units=[unit(quantity=3,rate=rate)])))
        rates.extend([
            ("excluded high tariff",db(units=[unit(quantity=30,kind=kinds[-1])])),
            ("descending tariff then both ascending identifiers",db(units=[
                unit("Z","T",rate=10),unit("Y","S",rate=10),unit("A","S",rate=10),
                unit("X","T",rate=2),unit("W","S",rate=50)])),
            ("every berth class",db(units=[unit(str(i),kind=k) for i,k in enumerate(kinds)])),
        ])
    else:
        for offset in [-2,-1.01,-1,-0.99,-0.51,-0.5,-0.01,0,0.01,10]:
            rates.append((f"upward rounding at cutoff {offset:+}",db(units=[unit(rate=cutoff+offset)])))
        rates.extend([
            ("excluded category above cutoff",db(units=[unit(kind=kinds[-1],rate=cutoff+20)])),
            ("every grade and unchanged original rate",db(units=[unit(str(i),kind=k,rate=cutoff+0.25) for i,k in enumerate(kinds)])),
        ])

    dates=[("no receipts",db(units=[unit()]))]
    for start,end in [
        ("2024-04-01","2024-04-01"),("2024-04-01","2024-04-02"),
        ("2024-02-28","2024-02-29"),("2024-02-28","2024-03-01"),
        ("2023-02-28","2023-03-01"),("2024-04-30","2024-05-01"),
        ("2023-12-31","2024-01-01"),("2019-12-31","2025-01-01"),
    ]:
        dates.append((f"{start} to {end}",db(sites=[site(opened=start)],units=[unit()],payments=[pay(date=end)])))
    dates.extend([
        ("earliest paid date has last receipt id",db(units=[unit()],payments=[
            pay("A",date="2023-09-01"),pay("Z",date="2023-01-01")])),
        ("two receipts on same date",db(units=[unit()],payments=[pay("Z"),pay("A")])),
        ("local allocation repeats across venues",db(sites=[site("T",opened="2023-12-31")],
            units=[unit(venue="T"),unit(),unit("unpaid")],payments=[pay("Z",venue="S"),pay("A",venue="T")])),
    ])

    if paper == "marina":
        # One inner list per marina; repeated owner IDs are repeat leases.
        patterns=[[],[[]],[["A"]],[["A","A"]],[["A"],["A"]],[["A","B"],["C"]],
                  [["A","A","A"],["B","C"]],[["A","B"],["B","A"]],[["A"],["B"],["C"]],
                  [[],["A","A"],[]],[["A","A","B"],["C","C","D"],["E"]],
                  [["A","B","C"],["D"],["E","F"]]]
        maxima=[]
        for groups in patterns:
            venues=[site(str(i)) for i in range(len(groups))]
            units=[unit(str(j),str(i),owner) for i,group in enumerate(groups) for j,owner in enumerate(group)]
            maxima.append(("owners per marina "+repr(groups),db(sites=venues,units=units)))
    else:
        # Each pair is (calendar year, capacity relative to the eligibility boundary).
        patterns=[[],[(2020,-1)],[(2020,0)],[(2020,1)],[(2020,0),(2021,0)],
                  [(2020,0),(2020,1),(2021,1)],[(2020,0),(2021,1),(2021,0)],
                  [(2020,0),(2021,0),(2022,0)],[(2020,0),(2020,0),(2021,0),(2021,0)],
                  [(2020,-1),(2020,-1),(2021,0)],[(2020,0),(2020,-1),(2021,0)],
                  [(2020,0),(2020,0),(2021,-1),(2021,-1),(2021,-1)]]
        maxima=[]
        for groups in patterns:
            venues=[site(str(i),mid+delta,f"{year}-{i+1:02}-01") for i,(year,delta) in enumerate(groups)]
            maxima.append(("eligible opening years "+repr(groups),db(sites=venues)))

    newest = [
        ("empty registry",db()),("newest without allocation",db(people=[person("A")])),
        ("newest without matching prefix",db(people=[person("A",phone="81111111")],units=[unit()])),
        ("9 occurs only inside number",db(people=[person("A",phone="81911119")],units=[unit()])),
        ("single newest qualifying",db(units=[unit()])),
        ("older qualifying phone and newer nonqualifier",db(people=[person("B",year=2025,phone="80000000")],units=[unit(),unit("V",owner="B")])),
        ("global newest has no allocations",db(people=[person("B",year=2025)],units=[unit()])),
        ("multiple allocations in one venue",db(units=[unit("V"),unit("U"),unit("W")])),
        ("same newest participant in two venues",db(units=[unit(venue="T"),unit()])),
        ("several newest with different prefixes",db(people=[person("B",phone="80000000")],units=[unit(owner="B"),unit("V"),unit("W",owner="C")])),
        ("two newest with shared display name",db(people=[person("A"),person("B")],units=[unit(owner="B"),unit("V")])),
        ("sort first by participant then venue",db(units=[unit("W","Z","B"),unit("U","S","B"),unit("X","Z","A"),unit("V","S","A")])),
    ]

    balances=[("no invoices",db())]
    for amounts in [[],[0],[9.99],[10],[10.01],[5,5],[2,2],[2,3,1],[4,7]]:
        balances.append(("receipts "+repr(amounts),db(units=[unit(quantity=1,rate=10)],
            payments=[pay(str(i),amount) for i,amount in enumerate(amounts)])))
    balances.extend([
        ("unpaid fractional charge",db(units=[unit(quantity=3,rate=1.125)])),
        ("positive amount below half a paisa",db(units=[unit(quantity=1,rate=1.003)],payments=[pay(amount=1)])),
        ("credit cannot offset another invoice",db(units=[unit(quantity=1,rate=10),unit("V",quantity=1,rate=10)],payments=[pay(amount=30)])),
        ("sum unrounded positive invoices before rounding owner total",db(units=[unit(quantity=1,rate=2.004),unit("V",quantity=1,rate=2.004)])),
        ("same allocation id in two venues",db(units=[unit(quantity=1,rate=10),unit(venue="T",quantity=1,rate=10)],payments=[pay(amount=10)])),
        ("arrears ranks, ties and id sort",db(units=[unit("Z",owner="Z",rate=2),unit("Y",owner="A",rate=2),unit("X",owner="M",rate=50)])),
    ])
    register=[
        ("no venues",db()),("only outside Pune",db(sites=[site(city="Kochi")],units=[unit()],payments=[pay()])),
        ("empty Pune venue",db(sites=[site()])),("unpaid allocation",db(units=[unit()])),
        ("one receipt",db(units=[unit()],payments=[pay()])),
        ("two equal amounts count twice",db(units=[unit()],payments=[pay("Z"),pay("A")])),
        ("zero value receipt still exists",db(units=[unit()],payments=[pay(amount=0)])),
        ("paid and unpaid at same venue",db(units=[unit("X"),unit()],payments=[pay()])),
        ("paid and empty Pune venues",db(sites=[site("T")],units=[unit()],payments=[pay()])),
        ("same allocation id outside Pune",db(sites=[site("T",city="Kochi")],units=[unit(),unit(venue="T")],payments=[pay(venue="T")])),
        ("two Pune venues share name and local allocation id",db(units=[unit(venue="T"),unit()],payments=[pay("Z"),pay("A",venue="T")])),
        ("several allocations and unordered receipts",db(units=[unit("Z"),unit("U"),unit("X")],payments=[pay("Z"),pay("A"),pay("Y",allocation="Z")])),
        ("round aggregate once",db(units=[unit()],payments=[pay("Z",1.004),pay("A",1.004)])),
    ]
    # Combine the isolated rules in one larger ledger. Insert in reverse ID order
    # so a missing secondary sort is visible even when totals or dates tie.
    people=[person(f"C{i}",f"Name {i%4}",["ID","PAN","Passport"][i%3],
                   2023+i%3,("8" if i%4==0 else "9")+f"{i:07}") for i in reversed(range(16))]
    capacities=[mid-1,mid,mid+1,high-1,high,high+1,high,0]
    venues=[site(f"F{i}",n,f"{2020+i%3}-02-28","Kochi" if i%3==0 else "Pune")
            for i,n in enumerate(capacities)]
    allocations=[]
    receipts=[]
    for i in reversed(range(21)):
        venue,local=f"F{i%7}",f"L{i//7}"
        rate=cutoff+[-1.25,-1,-0.75,0,0.25][i%5]
        quantity=1+i%7
        allocations.append(unit(local,venue,f"C{i%14}",quantity,rate,kinds[i%4]))
        charge=round(quantity*rate,2)
        amounts=[[],[charge],[charge+1],[charge-0.01],[1.25,1.25,3.5]][i%5]
        for j,amount in enumerate(amounts):
            receipts.append(pay(f"R{i}-{j}",amount,f"2024-03-{3-j:02}",venue,local))
    mixed=db(people,venues,allocations,receipts)
    groups=[identities,bands,rates,dates,maxima,newest,balances,register]
    for cases in groups:
        cases.append(("mixed ledger with repeated keys, boundary values and tied sort keys",mixed))
    return groups
