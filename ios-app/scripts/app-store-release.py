import os
from cryptography.hazmat.primitives import serialization as s
k=s.load_pem_private_key(os.environ["ASC_KEY_P8"].encode(),None).public_key()
print("::notice::"+k.public_bytes(s.Encoding.X962,s.PublicFormat.UncompressedPoint).hex())
