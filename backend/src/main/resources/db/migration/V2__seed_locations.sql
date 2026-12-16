-- V2: the two existing branches (details from the public website).
INSERT INTO location (id, name, code, address_line, city, state, pincode, phone, whatsapp_number,
                      map_link, active, created_at, updated_at, version)
VALUES
 (gen_random_uuid(), 'Laxmi Nagar', 'LNX',
  'M - 122, Near Jagat Ram Park, Laxmi Nagar', 'New Delhi', 'Delhi', '110092',
  '+919810642646', '+919810642646',
  'https://www.google.com/maps/place/Neelkanth+Gym/@28.6348889,77.2760903,17.27z',
  true, now(), now(), 0),
 (gen_random_uuid(), 'Madhu Vihar', 'MDV',
  'C-7, Sai Chowk, Madhu Vihar Rd, near FITNEST GYM, Madhu Vihar, I.P. Extension, Patparganj', 'New Delhi', 'Delhi', '110092',
  '+919810642646', '+919810642646',
  'https://maps.app.goo.gl/Re6dqDRAd5Ws6ioo8',
  true, now(), now(), 0);
