"""Author the distinct supplied SQL papers."""
from copy import deepcopy
from pathlib import Path
import sql_housing


SAMPLES = {
    "housing": ("Har-Ghar Portal", "Original sample paper", "The portal records housing projects, unit allotments and installment payments. Unit numbers are local to each project. The scan cuts off the Project table, so Sample 1 uses reconstructed details for P006.", [2,2,2,2,3,3,3,3]),
    "gift-shop": ("Gift-on-Click", "Sample sets 1, 4 and 5", "A gift shop records its catalogue, customer registrations and shipments.", [2, 2, 2, 2, 3, 3, 3, 3]),
    "gift-mock": ("Gift-order mock", "Sample set 2", "This four-question mock uses US cities. Questions follow the PDF page order (C, A, B, D). C uses two practice marks because its mark is not visible in the scan.", [2, 1, 2, 3]),
    "pizza-corner": ("Finch Street Pizza Corner", "Sample set 3", "Customers order pizzas with toppings for dine-in, takeaway or home delivery. Amount is the recorded order total.", [2, 2, 2, 2, 3, 3, 3, 3]),
}


def primary(column, size, prefix):
    return (column, f"VARCHAR({size}) PRIMARY KEY CHECK ({column} LIKE '{prefix}%')", f"Unique ID starting with {prefix}")


def foreign(column, size, table):
    return (column, f"VARCHAR({size}) REFERENCES {table}({column})", f"Identifies the matching {table} row")


GIFT_SCHEMA = {
    "Gift": [primary("GiftId",5,"G"), ("GiftName","VARCHAR(20) NOT NULL UNIQUE","Gift description"),
             ("Category","VARCHAR(15)","Gift category"), ("Price","DECIMAL(12,2) CHECK (Price>0)","Unit price"),
             ("Discount","DECIMAL(6,2)","Percentage off the unit price"), ("Availability","INTEGER","Units available")],
    "Customer": [primary("CustomerId",5,"C"), ("CustomerName","VARCHAR(15)","Registered name"), ("Location","VARCHAR(15)","Home city")],
    "GiftOrder": [("OrderId","INTEGER PRIMARY KEY","Order number"), foreign("CustomerId",5,"Customer"), foreign("GiftId",5,"Gift"),
                  ("Quantity","INTEGER","Units ordered"), ("ShippingCity","VARCHAR(15)","Destination city")],
}
PIZZA_SCHEMA = {
    "Customer": [primary("CustId",6,"C"), ("CustName","VARCHAR(25) NOT NULL","Customer name"),
                 ("MobileNumber","DECIMAL(10,0) NOT NULL","Ten-digit contact number"), ("EmailId","VARCHAR(25) NOT NULL","Email address")],
    "Pizza": [primary("PizzaId",10,"P"), ("PizzaName","VARCHAR(50) NOT NULL","Pizza name"),
              ("PizzaSize","CHAR(1) NOT NULL CHECK (PizzaSize IN ('R','M','L'))","Regular, medium or large"),
              ("PizzaRate","DECIMAL(12,2) NOT NULL","Pizza price")],
    "Topping": [primary("ToppingId",10,"T"), ("ToppingName","VARCHAR(50) NOT NULL","Topping name"),
                ("Type","CHAR(4) NOT NULL CHECK (Type IN ('V','NV'))","Vegetarian or non-vegetarian"),
                ("ToppingRate","DECIMAL(12,2) NOT NULL","Topping price")],
    "Orders": [primary("OrderId",10,"O"), foreign("CustId",6,"Customer"), foreign("PizzaId",10,"Pizza"), foreign("ToppingId",10,"Topping"),
               ("DeliveryMode","CHAR(4) CHECK (DeliveryMode IN ('D','HD','TA'))","Dine-in, home delivery or takeaway"),
               ("Amount","DECIMAL(12,2) NOT NULL","Recorded amount for this order")],
}


def gift_sample(us):
    gifts = [
        ["G101","Dream Catcher","Showpiece",500,10,63], ["G102","Cinnamon Candles","Home Decor",550,5,35],
        ["G103","Watch Box","Utilities",2000,20,18], ["G104","Music Plant Lamp","Home Decor",1500,15,5],
        ["G105","Crystal Platter","Utilities",2999,7,10], ["G106","Crystal Chariot","Showpiece",2000,15,32],
        ["G107","Wood Coaster Set","Utilities",1300,30,30], ["G108","Golden Foil Rose","Showpiece",500,30,30],
        ["G109","Photo Frames","Home Decor",500,30,30],
    ]
    cities = ["New York","Boston","Chicago","Seattle","Austin"] if us else ["Delhi","Bangalore","Mumbai","Mysore","Chennai"]
    customers = [[f"C{101+i}", name, cities[city]] for i,(name,city) in enumerate([
        ("Jack",0),("John",1),("Sam",2),("Andrew",1),("Anne",0),("Maria",2),("Jeny",1)])]
    orders = [[1001+i,f"C{c}",f"G{g}",q,cities[s]] for i,(c,g,q,s) in enumerate([
        (102,104,2,0),(103,102,5,1),(105,101,3,1),(102,104,1,1),(101,103,9,3),
        (102,101,8,2),(105,106,4,4),(105,107,4,4),(105,108,5,2),(106,105,6,3)])]
    return [gifts,customers,orders]


def pizza_sample():
    customers = [[f"C{101+i}",name,phone,email] for i,(name,phone,email) in enumerate([
        ("Samuel",9635268900,"samuel@abc.com"),("Lisa",9639868987,"lisa@abc.com"),("George",9635268947,"george@ghc.com"),
        ("John",9635268586,"john@xyz.com"),("Elizabeth",9635268231,"elizabeth@abc.com"),("Jack",9635268232,"jack@abc.com")])]
    pizzas = [[f"P{101+i}",name,size,rate] for i,(name,size,rate) in enumerate([
        ("Margherita","R",85),("Spicy Triple Tango","M",220),("Chicken Mexicana","L",268),
        ("Cloud Nine","R",245),("Creamy Chicken Carbonara","M",485),("Garlic Prawn","L",495)])]
    toppings = [["T101","Single Cheese Topping","V",50],["T102","Golden Corn Jalapeno","V",100],
                ["T103","Spicy Chicken Fresh Herbs","NV",150],["T104","Hot N Spicy Chicken","NV",200]]
    orders = [[f"O{101+i}",f"C{c}",f"P{p}",f"T{t}",m,a] for i,(c,p,t,m,a) in enumerate([
        (101,101,101,"D",135),(105,102,102,"D",320),(106,103,103,"TA",428),(101,103,103,"HD",448),
        (102,105,103,"HD",665),(103,102,103,"HD",400),(101,102,101,"D",270),(105,103,102,"HD",398),
        (104,104,103,"D",395),(105,105,101,"TA",545)])]
    return [customers,pizzas,toppings,orders]


def scenarios(key):
    pizza = key == "pizza-corner"
    base = pizza_sample() if pizza else gift_sample(key == "gift-mock")
    cases = [("Printed sample",base)]

    def variant(label):
        rows = deepcopy(base)
        cases.append((label,rows))
        return rows

    small = variant("One order")
    small[-1] = small[-1][:1]
    cases.append(("Empty database",[[] for _ in base]))
    variant("Registered with no orders")[-1].clear()
    for n in range(3):
        rows = variant(f"Partial order history {n+1}")
        rows[-1] = rows[-1][n::3]
    rows = variant("Repeated purchase with another order number")
    extra = rows[-1][0].copy()
    extra[0] = "O200" if pizza else 2000
    rows[-1].append(extra)

    if pizza:
        for label,table,column,value in [
                ("Every pizza at the price threshold",1,3,200),("All toppings at the price threshold",2,3,200),
                ("All vegetarian toppings",2,2,"V"),("Only non-vegetarian toppings",2,2,"NV"),
                ("All orders equal to the average",3,5,210),("Only dine-in orders",3,4,"D"),
                ("No medium pizzas",1,2,"R"),("No regular pizzas",1,2,"M"),
                ("Uppercase second letter",0,1,"JAY"),("Same twelve-character email",0,3,"abcd@abc.com"),
                ("All purchases by one customer",3,1,"C103"),("All receipts for one pizza",3,2,"P105")]:
            rows = variant(label)
            for row in rows[table]:
                row[column] = value
        rows = variant("Same pizza and topping across three modes")
        rows[-1].append(["O120","C106","P101","T101","HD",150])
        rows[-1].append(["O121","C106","P101","T101","TA",145])
    else:
        for label,table,column,value in [
                ("Availability exactly forty",0,5,40),("Availability exactly ten",0,5,10),
                ("All utilities",0,2,"Utilities"),("All home decor",0,2,"Home Decor"),
                ("All discounts zero",0,4,0),("Fractional discount",0,4,12.5),
                ("Orders at equal quantities",2,3,5),("No destination qualifies",2,4,"Pune"),
                ("All customers from Bangalore",1,2,"Bangalore"),("All names four characters",1,1,"Anne"),
                ("Every order from one buyer",2,1,"C107"),("All orders share one gift",2,2,"G104")]:
            rows = variant(label)
            for row in rows[table]:
                row[column] = value
        rows = variant("Tied winners and fractional bills")
        rows[0][0][3:5] = [100.55,10]
        rows[-1] = [[2001,"C101","G101",1,"Boston"],[2002,"C102","G101",1,"Mysore"]]
    return cases


def build_sample(key, database):
    title,source,story,marks = SAMPLES[key]
    schema = {"housing":sql_housing.SCHEMA, "pizza-corner":PIZZA_SCHEMA}.get(key,GIFT_SCHEMA)
    tables = list(schema)
    unique = {**sql_housing.KEYS, "Pizza":["UNIQUE (PizzaName,PizzaSize)"], "Topping":["UNIQUE (ToppingName,Type)"]}
    keys = [unique.get(name,[]) for name in tables]
    ddl = []
    for (name,columns),constraints in zip(schema.items(),keys,strict=True):
        declarations = [f"{n} {typ}" for n,typ,_ in columns] + constraints
        ddl.append(f"CREATE TABLE {name} ("+", ".join(declarations)+")")
    text = Path(__file__).with_name("sql_samples.txt").read_text(encoding="utf-8")
    section = text.split("## "+key+"\n",1)[1].split("## ",1)[0].strip()
    questions = []
    for block,weight in zip(section.split("\n\n"),marks,strict=True):
        heading,prompt,sql = block.splitlines()
        questions.append(dict(title=heading,prompt=prompt,sql=sql,marks=weight,ordered=" ORDER BY " in sql.upper(),expected=[]))
    cases = sql_housing.cases() if key == "housing" else scenarios(key)
    for _,rows in cases:
        db = database(ddl,tables,rows)
        for q in questions:
            result = db(q["sql"])
            q["columns"] = result["columns"]
            q["expected"].append(result["rows"])
    return dict(id=key,title=title,source=source,story=story,tables=tables,structure=list(schema.values()),
                keys=keys,ddl=ddl,questions=questions,fixtures=[rows for _,rows in cases]), [name for name,_ in cases]
