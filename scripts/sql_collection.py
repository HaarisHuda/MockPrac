"""Seven practice papers using the same four-table exam format as the originals."""
import copy
import re
from pathlib import Path


CATALOG = {
    "library": ("Community libraries", "Reader Branch Loan FineReceipt", "A library network lends books in daily blocks. Each loan records its duration and daily charge. Branches collect fines and fees in instalments.", "A-Fiction B-History"),
    "rail": ("Regional rail reservations", "Passenger Station Reservation TicketReceipt", "Passengers reserve seats at regional stations. The fare is quoted per traveller and a party can pay in several instalments.", "A-Express B-Local"),
    "museum": ("Museum admissions", "Visitor Gallery Visit AdmissionReceipt", "A visitor can book a party at several galleries. Admission is priced per person, and the cashier records each receipt against a particular visit.", "A-Art B-History"),
    "studio": ("Recording studio bookings", "Client Room Session Deposit", "Clients hire recording rooms by the hour. A client may reserve the same room more than once and make separate deposits against each reservation.", "A-Audio B-Mix"),
    "clinic": ("Community clinic accounts", "Patient Clinic Appointment Copayment", "Clinics schedule appointments in consultation units. Each appointment has a rate per unit and can receive several copayments, including credits above the charge.", "A-General B-Dental"),
    "freight": ("Freight dispatch", "Shipper Depot Shipment Remittance", "Depots charge for shipments by weight unit. A shipper can use multiple depots; the accounts desk records each remittance against a depot's local shipment number.", "A-Air B-Road"),
    "observatory": ("Observatory time allocation", "Observer Observatory Observation GrantReceipt", "Observers reserve telescope hours across sites. The charge is based on hours and the booked hourly rate. Grant receipts can settle a session in several payments.", "A-Optical B-Radio"),
}

TOPICS = {"self-joins": "Self joins", "outer-joins": "Outer joins",
          "independent-subqueries": "Independent subqueries", "correlated-subqueries": "Dependent (correlated) subqueries"}


def subquery_fixtures(cases):
    # Give both playlists a worked example with cross-club matches and payment history.
    sample = copy.deepcopy(cases[0][1])
    sample[0].append(["M7","Neel Roy","Indore","Standard","2024-02-28","87001001"])
    sample[2].extend([["S3","F1","M7","B-Swim",1,41,"2024-03-06"],
                      ["S2","F1","M3","B-Swim",2,20.5,"2024-03-06"],
                      ["S1","F2","M5","Open",1,10,"2024-03-06"]])
    sample[3].extend([["R9","S1","E1",14,"2024-03-06"],["R10","S2","F1",20,"2024-03-06"],
                      ["R11","S1","F2",5,"2024-03-06"]])
    boundary = copy.deepcopy(sample)
    boundary[3] = [["P1","S1","E1",1,"2024-03-01"],["P2","S1","E1",2,"2024-03-08"],
                   ["P3","S1","E1",4,"2024-03-16"],["P4","S2","E1",9,"2024-03-09"]]
    peers = copy.deepcopy(sample)
    peers[1][1][4] = peers[1][2][4]
    peers[2].append(["S1","G1","M1","B-Swim",1,41,"2024-02-29"])
    peers[3].extend([["P5","S1","G1",20,"2024-03-06"],["P6","S1","G1",20,"2024-03-06"]])
    return [("sports club accounts",sample), *cases[1:],
            ("tied opening dates and repeated visits on registration day",peers),
            ("seven-day and eight-day payment gaps",boundary)]


def topic_fixtures(cases):
    # A busy sports register also contains namesakes, quiet clubs and unpaid bookings.
    busy = copy.deepcopy(cases[0][1])
    members, sites, entries, payments = busy
    members.extend([["M5","Asha Rao","Pune","Standard","2024-02-29","91000001"],
                    ["M6","Lina Sen","Indore",None,"2024-03-01",None]])
    sites.append(["S5","Club West","Kochi",110,"2024-02-29"])
    entries.extend([["S1","E4","M2","A-Tennis",2,20.5,"2024-02-29"],
                    ["S3","E2","M1","A-Tennis",2,20.5,"2024-03-01"],
                    ["S1","E5","M1","B-Swim",1,10,"2024-03-06"]])
    payments.extend([["R6","S2","E1",7,"2024-03-01"],["R7","S1","E2",15,"2024-03-01"],
                     ["R8","S3","E2",41,"2024-03-01"]])
    variants = []
    for field, value, label in [(1,"Sam Lee","three identical names"),(2,"Pune","same home city"),
                                (3,None,"all tiers missing"),(5,None,"all phones missing")]:
        rows = copy.deepcopy(busy)
        for member in rows[0]:
            member[field] = value
        variants.append((label,rows))
    rows = copy.deepcopy(busy)
    for site in rows[1]:
        site[3] = 60
    variants.append(("all capacities equal to the average",rows))
    rows = copy.deepcopy(busy)
    rows[2].extend([["S4","F1","M6","B-Swim",1,10,"2024-04-01"],
                    ["S4","F2","M6","B-Swim",1,10,"2024-04-08"],
                    ["S4","F3","M6","B-Swim",1,10,"2024-04-16"]])
    variants.append(("follow-up exactly seven and eight days later",rows))
    return [("sports club ledger",busy), cases[1], *cases[2:], *variants]


def datasets(categories, title):
    a, b = categories.split()
    people = [
        ["M1"," Asha Rao ","Pune","Standard","2024-02-29","91000001"],
        ["M2","avi Das","Pune",None,"2023-02-28",None],
        ["M3","Asha Rao","Kochi","Plus","2024-03-01","81000002"],
        ["M4","Dev Sen","Surat","Standard","2024-02-01","91000003"],
    ]
    sites = [[f"S{i}",f"{title} {name}",city,cap,date] for i,(name,city,cap,date) in enumerate([
        ("North","Pune",60,"2024-02-28"),("Central","Pune",40,"2024-02-29"),
        ("Harbour","Kochi",110,"2023-12-01"),("East","Surat",20,"2024-01-01")],1)]
    entries = [
        ["S1","E1","M1",a,1,10.25,"2024-02-28"],["S1","E2","M1",a,4,20.5,"2024-02-29"],
        ["S2","E1","M1",a,2,20.5,"2024-02-28"],["S2","E3","M2",b,2,0,"2024-02-29"],
        ["S3","E1","M3",b,3,12,"2024-02-29"],["S1","E3","M3","Open",2,12,"2024-03-01"]]
    receipts = [
        ["R1","S1","E1",7,"2024-03-01"],["R2","S1","E1",7,"2024-03-02"],
        ["R3","S1","E2",0,"2024-02-29"],["R4","S3","E1",36,"2024-03-01"],
        ["R5","S2","E1",20,"2024-02-28"]]
    base = [people,sites,entries,receipts]
    small = [[people[1]], [sites[1]], [["S2","E4","M2",a,1,15,"2024-02-29"]], []]
    cases = [("sample ledger", base), ("single unpaid booking", small)]

    def variant(label):
        data = copy.deepcopy(base)
        cases.append((label, data))
        return data

    cases.extend([("empty register",[[],[],[],[]]), ("no activity",[people,sites,[],[]]),
                  ("all unpaid",[people,sites,entries,[]])])
    data = variant("distinct identities with identical raw names")
    data[0][2][1] = data[0][0][1]
    data = variant("only zero-valued receipts")
    for r in data[3]:
        r[3] = 0
    data = variant("settled exactly with equal instalments")
    data[3] = [[f"P{i}{j}",s,e,n*r/2,date] for i,(s,e,_,_,n,r,date) in enumerate(entries) for j in (0,1)]
    data = variant("credit and shortfall at one site")
    data[3] += [["K1","S1","E1",800,"2024-03-01"]]
    data = variant("every rate tied")
    for e in data[2]:
        e[5] = 9.75
    data = variant("month and quarter boundaries")
    for i,e in enumerate(data[2]):
        e[6] = ["2023-12-31","2024-01-01","2024-03-31","2024-04-01","2024-09-30","2024-10-01"][i]
    data = variant("same month across years and repeated dates")
    for r,d in zip(data[3],["2024-02-28","2024-02-28","2023-02-28","2023-02-27","2024-03-02"]):
        r[4] = d
    data = variant("delimiter missing, repeated or at end")
    for e,cat in zip(data[2],["A-X-Y","B-","Open","-X","A-a","A-A"]):
        e[3] = cat
    data = variant("null and short contact fields")
    for m,phone,tier in zip(data[0],[None,"07","0009","12340005"],[None,None,"Standard","Plus"]):
        m[4],m[5],m[3] = "2020-02-29",phone,tier
    data = variant("city totals at threshold and identical venue names")
    for s,cap in zip(data[1],[50,50,99,101]):
        s[1],s[3] = "Central",cap
    data = variant("equal observer totals and tied first bookings")
    data[2] += [["S1","E4","M3",b,3,20.5,"2024-02-28"]]
    data = variant("boundary quantities and fractional rounding")
    for i,e in enumerate(data[2]):
        e[4],e[5] = i+1,[1.25,1,1.75,0.25,0,12.125][i]
    data = variant("all activity in home city")
    for m in data[0]:
        m[2] = "Pune"
    for s in data[1]:
        s[2] = "Pune"
    data = variant("reverse insertion order")
    for table in data:
        table.reverse()
    data = variant("payments on same day and two days later")
    data[3] = [["T1","S1","E1",15,"2024-02-28"],["T2","S1","E1",15,"2024-03-01"],
               ["T3","S2","E1",42,"2024-03-01"]]
    data = variant("same receipt amount and date at different sites")
    data[3] = [[f"K{i}",s,e,7,"2024-02-29"] for i,(s,e,*_) in enumerate(entries)]
    return cases


def two_mark_cases(categories):
    a,b = categories.split()
    rows = [
        [["X9","Mira","Pune",None,"2024-02-29",None],["X2","Mira","Pune","Plus","2024-03-01",None],
         ["X7","Dev","Kochi",None,"2024-03-01",None]],
        [["V7","Central","Pune",60,"2024-02-28"],["V2","Central","Surat",59,"2024-02-29"],
         ["V3","Annex","Kochi",80,"2024-03-01"]],
        [["V7","L1","X9",a,4,2.345,"2024-02-29"],["V2","L1","X2",b,3,1,"2024-03-02"],
         ["V7","L2","X9",a,1,0,"2024-02-28"],["V7","L3","X2",b,1,1,"2024-02-29"],
         ["V7","L4","X2",b,1,1,"2024-03-02"]],
        [["R9","V7","L1",8.25,"2024-02-28"],["R2","V2","L1",0,"2024-03-01"],
         ["R4","V7","L1",8.25,"2024-03-01"],["R7","V7","L2",7.25,"2024-03-02"]]
    ]
    single = copy.deepcopy(rows)
    single[2] = [["V2","L1","X7",b,3,2.345,"2024-02-29"]]
    single[3] = [["R1","V2","L1",0,"2024-02-29"]]
    return [("shared names and local numbers",rows),("one booking and a zero receipt",single)]


def build_extra(key, database):
    topic = key in TOPICS
    if topic:
        title = TOPICS[key]
        names = "Member Club Booking Receipt"
        story = ("A sports network registers members at clubs and bills bookings by the hour. "
                 "Booking numbers are local to each club. A booking can have several receipts.")
        if key == "independent-subqueries":
            story += " Use a subquery that can run on its own, without referencing columns from the outer query."
        elif key == "correlated-subqueries":
            story += " Use a correlated subquery that refers to the row being considered by the outer query."
        categories = "A-Tennis B-Swim"
    else:
        title, names, story, categories = CATALOG[key]
    tables = names.split()
    mapping = {}
    for term,name in zip(("Member","Site","Entry","Payment"),tables):
        mapping[term], mapping[term+"Id"] = name, name+"Id"
    mapping["SiteName"] = tables[1]+"Name"
    def expand(text):
        return re.sub(r"\b\w+\b", lambda m: mapping.get(m[0],m[0]), text)

    pk = "VARCHAR(255) PRIMARY KEY NOT NULL"
    text = "VARCHAR(255) NOT NULL"
    structure = [[("MemberId",pk,"Registration number"),("DisplayName",text,"Name as entered, possibly shared"),
                  ("HomeCity",text,"City of residence"),("Tier","VARCHAR(255)","Optional membership tier"),
                  ("JoinedOn","DATE NOT NULL","Registration date, YYYY-MM-DD"),("Phone","VARCHAR(255)","Optional contact number stored as text")],
                 [("SiteId",pk,"Venue identifier"),("SiteName",text,"Venue name"),("City",text,"Location"),
                  ("Capacity","INTEGER NOT NULL","Published capacity"),("Opened","DATE NOT NULL","Opening date, YYYY-MM-DD")],
                 [("SiteId",text,"Issuing venue"),("EntryId",text,"Local number within venue"),("MemberId",text,"Registered customer"),
                  ("Category",text,"Service code as recorded"),("Qty","INTEGER NOT NULL CHECK (Qty>0)","Positive billable units"),
                  ("UnitRate","DECIMAL(18,6) NOT NULL","Rate per unit in INR"),("BookedOn","DATE NOT NULL","Booking date, YYYY-MM-DD")],
                 [("PaymentId",pk,"Unique receipt number"),("SiteId",text,"Issuing venue"),("EntryId",text,"Local booking number"),
                  ("Amount","DECIMAL(18,6) NOT NULL","Receipt value in INR"),("PaidOn","DATE NOT NULL","Receipt date, YYYY-MM-DD")]]
    structure = [[(expand(n),t,d) for n,t,d in table] for table in structure]
    keys = [[],[],[expand(k) for k in ("PRIMARY KEY (SiteId,EntryId)","FOREIGN KEY (SiteId) REFERENCES Site(SiteId)",
            "FOREIGN KEY (MemberId) REFERENCES Member(MemberId)")],[expand("FOREIGN KEY (SiteId,EntryId) REFERENCES Entry(SiteId,EntryId)")]]
    ddl = [f"CREATE TABLE {name} ({', '.join([n+' '+t for n,t,_ in cols]+constraints)});"
           for name,cols,constraints in zip(tables,structure,keys)]
    source = Path(__file__).with_name("sql_topics.txt" if topic else "sql_papers.txt").read_text(encoding="utf-8")
    section = source.split("## "+key+"\n",1)[1].split("## ",1)[0].strip()
    questions = []
    for index,block in enumerate(section.split("\n\n")):
        heading,prompt,sql = block.splitlines()
        sql = expand(sql)
        questions.append(dict(title=heading,prompt=expand(prompt),sql=sql,ordered=" ORDER BY " in sql,
                              marks=2 if index < (10 if topic else 4) else 3,expected=[]))
        if key in CATALOG and index in (2,3):
            questions[-1]["answerKey"] = f"{index}-v2"
    fixtures = datasets(categories,tables[1])
    if topic:
        fixtures = topic_fixtures(fixtures)
    timed_topic = key in ("independent-subqueries", "correlated-subqueries")
    if timed_topic:
        fixtures = subquery_fixtures(fixtures)
    for _,rows in fixtures:
        db = database(ddl,tables,rows)
        for q in questions:
            result = db(q["sql"])
            q["columns"] = result["columns"]
            q["expected"].append(result["rows"])
    return dict(id=key,title=title,story=story,tables=tables,structure=structure,keys=keys,ddl=ddl,
                fixtures=[rows for _,rows in fixtures],questions=questions,
                **({"timedTopic": True} if timed_topic else {})), [label for label,_ in fixtures]
