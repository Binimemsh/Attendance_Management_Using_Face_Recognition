package com.dbu.vehicle_rental;

import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private EditText etCustomerName, etRentalDays;
    private CheckBox cbMotorcycle, cbBajaj, cbCar, cbMinibus;
    private RadioGroup rgRentalCategory;
    private Button btnCalculate, btnClear;

    private TextView tvResultCustomerName, tvResultVehicles, tvResultCategory;
    private TextView tvResultRentalDays, tvResultTotalCost, tvResultDiscount, tvResultFinalPayment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etCustomerName = findViewById(R.id.etCustomerName);
        etRentalDays = findViewById(R.id.etRentalDays);

        cbMotorcycle = findViewById(R.id.cbMotorcycle);
        cbBajaj = findViewById(R.id.cbBajaj);
        cbCar = findViewById(R.id.cbCar);
        cbMinibus = findViewById(R.id.cbMinibus);

        rgRentalCategory = findViewById(R.id.rgRentalCategory);

        btnCalculate = findViewById(R.id.btnCalculate);
        btnClear = findViewById(R.id.btnClear);

        tvResultCustomerName = findViewById(R.id.tvResultCustomerName);
        tvResultVehicles = findViewById(R.id.tvResultVehicles);
        tvResultCategory = findViewById(R.id.tvResultCategory);
        tvResultRentalDays = findViewById(R.id.tvResultRentalDays);
        tvResultTotalCost = findViewById(R.id.tvResultTotalCost);
        tvResultDiscount = findViewById(R.id.tvResultDiscount);
        tvResultFinalPayment = findViewById(R.id.tvResultFinalPayment);

        btnCalculate.setOnClickListener(v -> calculate());
        btnClear.setOnClickListener(v -> clearFields());
    }

    private void calculate() {

        String name = etCustomerName.getText().toString().trim();
        if (name.isEmpty()) {
            etCustomerName.setError("Customer name is required");
            return;
        }

        double dailyCost = 0;
        StringBuilder vehicles = new StringBuilder();

        if (cbMotorcycle.isChecked()) {
            dailyCost += 500;
            vehicles.append("Motorcycle, ");
        }
        if (cbBajaj.isChecked()) {
            dailyCost += 800;
            vehicles.append("Bajaj, ");
        }
        if (cbCar.isChecked()) {
            dailyCost += 2000;
            vehicles.append("Car, ");
        }
        if (cbMinibus.isChecked()) {
            dailyCost += 3000;
            vehicles.append("Minibus, ");
        }

        if (dailyCost == 0) {
            Toast.makeText(this, "Please select at least one vehicle", Toast.LENGTH_SHORT).show();
            return;
        }

        String vehicleList = vehicles.substring(0, vehicles.length() );
        int categoryId = rgRentalCategory.getCheckedRadioButtonId();
        if (categoryId == -1) {
            Toast.makeText(this, "Please select a rental category", Toast.LENGTH_SHORT).show();
            return;
        }

        String category = (categoryId == R.id.rbNormal) ? "Normal" : "Premium";
        boolean isPremium = (categoryId == R.id.rbPremium);
        String daysStr = etRentalDays.getText().toString().trim();
        if (daysStr.isEmpty()) {
            etRentalDays.setError("Rental days is required");
            return;
        }
        int days;
        days = Integer.parseInt(daysStr);
        if (days <= 0) {
                etRentalDays.setError("Rental days must be a positive number");
                return;
            }

        double totalCost = dailyCost * days;
        double discount = isPremium ? (totalCost * 10 / 100) : 0;
        double finalPayment = totalCost - discount;

        tvResultCustomerName.setText("Customer Name: " + name);
        tvResultVehicles.setText("Selected Vehicles: " + vehicleList);
        tvResultCategory.setText("Rental Category: " + category);
        tvResultRentalDays.setText("Rental Days: " + days);
        tvResultTotalCost.setText("Total Rental Cost: " + totalCost + " ETB");
        tvResultDiscount.setText("Discount: " + discount + " ETB");
        tvResultFinalPayment.setText("Final Payment: " + finalPayment + " ETB");
    }
    private void clearFields() {
        etCustomerName.setText("");
        etCustomerName.setError(null);
        etRentalDays.setText("");
        etRentalDays.setError(null);
        cbMotorcycle.setChecked(false);
        cbBajaj.setChecked(false);
        cbCar.setChecked(false);
        cbMinibus.setChecked(false);
        rgRentalCategory.clearCheck();

        tvResultCustomerName.setText("Customer Name: -");
        tvResultVehicles.setText("Selected Vehicles: -");
        tvResultCategory.setText("Rental Category: -");
        tvResultRentalDays.setText("Rental Days: -");
        tvResultTotalCost.setText("Total Rental Cost: -");
        tvResultDiscount.setText("Discount: -");
        tvResultFinalPayment.setText("Final Payment: -");
    }
}